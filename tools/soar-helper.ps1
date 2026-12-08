# SoarClient-Custom build helper (PowerShell 5.1 compatible).
# Called from 一键构建.bat only. No state, no secrets, no network.
#
# Every action can write a machine-readable KEY=VALUE file when -OutFile is given,
# so the batch file never parses free-form text and never builds JSON by hand.
# Exit codes: 0 ok, 1 blocked (Minecraft running), 2 no match / bad input,
#             3 unknown (could not inspect), 4 write / validate failure.
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('hash', 'mc-process', 'jar-info', 'manifest-sync', 'manifest-check', 'installer-sync', 'tail')]
    [string]$Action,

    [string]$Path,
    [string]$JarPath,
    [string]$OutFile,
    [string]$LibName = 'soarclient',
    [string]$LibVersion = '7.1.2',
    [ValidateSet('sha1', 'sha256')]
    [string]$Algorithm = 'sha256',
    [string]$Sha1,
    [int]$Tail = 60
)

$ErrorActionPreference = 'Stop'
[System.Threading.Thread]::CurrentThread.CurrentCulture = [System.Globalization.CultureInfo]::InvariantCulture
$CRLF = [string][char]13 + [string][char]10

function Out([string]$s) { [Console]::Out.WriteLine($s) }

function Write-Utf8NoBom([string]$file, [string]$text) {
    $enc = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($file, $text, $enc)
}

function Result([string[]]$lines) {
    if ($OutFile) {
        $sb = New-Object System.Text.StringBuilder
        foreach ($l in $lines) { [void]$sb.Append($l); [void]$sb.Append($CRLF) }
        Write-Utf8NoBom $OutFile $sb.ToString()
    }
    foreach ($l in $lines) { Out $l }
}

function Get-Hash([string]$file, [string]$algo) {
    return (Get-FileHash -Algorithm $algo.ToUpperInvariant() -LiteralPath $file).Hash.ToLowerInvariant()
}

function Get-Stamp() { return (Get-Date -Format 'yyyyMMdd-HHmmss') }

function Backup-File([string]$file) {
    $bak = $file + '.bak-' + (Get-Stamp)
    Copy-Item -LiteralPath $file -Destination $bak -Force
    if (-not (Test-Path -LiteralPath $bak -PathType Leaf)) { return '' }
    return $bak
}

switch ($Action) {

    'hash' {
        if (-not $Path) { Result @('STATUS=NOPATH'); exit 2 }
        if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { Result @('STATUS=NOFILE'); exit 2 }
        try { $h = Get-Hash $Path $Algorithm } catch { Result @('STATUS=HASHFAIL', ('DETAIL=' + $_.Exception.Message)); exit 4 }
        Result @('STATUS=OK', ('HASH=' + $h), ('ALGORITHM=' + $Algorithm.ToLowerInvariant()))
        exit 0
    }

    'mc-process' {
        # Only a command line that looks like a Minecraft launch counts. Any other
        # Java process is "some other program" and must NOT block a deploy.
        $procs = $null
        try {
            $procs = @(Get-CimInstance -ClassName Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" -ErrorAction Stop)
        } catch {
            Result @('STATUS=UNKNOWN', 'DETAIL=CIM_QUERY_FAILED')
            exit 3
        }
        if ($procs.Count -eq 0) { Result @('STATUS=NONE', 'COUNT=0'); exit 0 }

        $hits = @()
        $other = 0
        $blind = 0
        foreach ($p in $procs) {
            $cl = $p.CommandLine
            if ([string]::IsNullOrWhiteSpace($cl)) { $blind++; continue }
            if ($cl -match '(?i)net\.minecraft\.client\.main\.Main|net\.minecraft\.launchwrapper|cpw\.mods|net\.minecraftforge|--gameDir') {
                $hits += , @($p.ProcessId, $cl)
            } else {
                $other++
            }
        }
        if ($hits.Count -gt 0) {
            $lines = @('STATUS=RUNNING', ('COUNT=' + $hits.Count))
            $i = 0
            foreach ($h in $hits) {
                $ex = [string]$h[1]
                if ($ex.Length -gt 160) { $ex = $ex.Substring(0, 160) + '...' }
                $lines += ('PID' + $i + '=' + [string]$h[0] + ' ' + $ex)
                $i++
                if ($i -ge 5) { break }
            }
            Result $lines
            exit 1
        }
        if ($blind -gt 0) {
            Result @('STATUS=UNKNOWN', 'DETAIL=NO_CMDLINE', ('OTHER=' + $other))
            exit 3
        }
        Result @('STATUS=OTHER_JAVA', ('COUNT=' + $other))
        exit 0
    }

    'jar-info' {
        # One call answers: size, sha1, entry count, and whether the files that
        # must ship (mixin config / refmap / licence) are actually inside.
        if (-not $Path) { Result @('STATUS=NOPATH'); exit 2 }
        if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { Result @('STATUS=NOFILE'); exit 2 }
        $size = (Get-Item -LiteralPath $Path).Length
        $sha = Get-Hash $Path 'sha1'
        $entries = 0
        $hasMixins = 0
        $hasRefmap = 0
        $hasLicense = 0
        try {
            Add-Type -AssemblyName System.IO.Compression.FileSystem -ErrorAction Stop
            $zip = [System.IO.Compression.ZipFile]::OpenRead($Path)
            try {
                foreach ($e in $zip.Entries) {
                    if ([string]::IsNullOrEmpty($e.FullName)) { continue }
                    $entries++
                    $n = $e.FullName
                    if ($n -eq 'mixins.soar.json') { $hasMixins = 1 }
                    elseif ($n -eq 'mixins.soar.refmap.json') { $hasRefmap = 1 }
                    elseif ($n -eq 'LICENSE' -or $n -eq 'LICENSE.txt') { $hasLicense = 1 }
                }
            } finally {
                $zip.Dispose()
            }
        } catch {
            Result @('STATUS=BADZIP', ('DETAIL=' + $_.Exception.Message), ('SIZE=' + $size))
            exit 2
        }
        if ($entries -eq 0) { Result @('STATUS=EMPTY', ('SIZE=' + $size)); exit 2 }
        Result @(
            'STATUS=OK',
            ('SIZE=' + $size),
            ('SHA1=' + $sha),
            ('ENTRIES=' + $entries),
            ('MIXINS=' + $hasMixins),
            ('REFMAP=' + $hasRefmap),
            ('LICENSE=' + $hasLicense)
        )
        exit 0
    }

    'manifest-sync' {
        if (-not $Path) { Result @('STATUS=NOPATH'); exit 2 }
        if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { Result @('STATUS=NOFILE'); exit 2 }
        if (-not $JarPath -or -not (Test-Path -LiteralPath $JarPath -PathType Leaf)) { Result @('STATUS=NOJAR'); exit 2 }

        $size = (Get-Item -LiteralPath $JarPath).Length
        $sha = Get-Hash $JarPath 'sha1'
        $wantName = 'soar:' + $LibName + ':' + $LibVersion
        $wantFile = $LibName + '-' + $LibVersion + '.jar'

        $text = [System.IO.File]::ReadAllText($Path)
        try { $json = $text | ConvertFrom-Json } catch { Result @('STATUS=BADJSON', ('DETAIL=' + $_.Exception.Message)); exit 2 }
        if (-not $json.libraries) { Result @('STATUS=NOLIBRARIES'); exit 2 }
        $libs = @($json.libraries)

        $index = -1
        $matchedBy = ''
        for ($i = 0; $i -lt $libs.Count; $i++) {
            $lib = $libs[$i]
            if (-not $lib) { continue }
            if ($lib.name -and ($lib.name -eq $wantName)) { $index = $i; $matchedBy = 'name'; break }
        }
        if ($index -lt 0) {
            for ($i = 0; $i -lt $libs.Count; $i++) {
                $lib = $libs[$i]
                if (-not $lib) { continue }
                if ($lib.downloads -and $lib.downloads.artifact -and $lib.downloads.artifact.path) {
                    $p = [string]$lib.downloads.artifact.path
                    if ($p.EndsWith('/' + $wantFile, [System.StringComparison]::OrdinalIgnoreCase)) {
                        $index = $i; $matchedBy = 'artifact.path'; break
                    }
                }
            }
        }
        if ($index -lt 0) { Result @('STATUS=NOMATCH', ('DETAIL=' + $wantName)); exit 2 }

        $lib = $libs[$index]
        if (-not $lib.downloads -or -not $lib.downloads.artifact) {
            Result @('STATUS=NOSTRUCTURE', ('DETAIL=' + [string]$lib.name))
            exit 2
        }
        $oldSize = $lib.downloads.artifact.size
        $oldSha = $lib.downloads.artifact.sha1
        $artifactPath = [string]$lib.downloads.artifact.path

        if (([long]$oldSize -eq [long]$size) -and ([string]$oldSha -eq $sha)) {
            Result @('STATUS=UNCHANGED', ('SIZE=' + $size), ('SHA1=' + $sha), ('ENTRY=' + $artifactPath))
            exit 0
        }

        $lib.downloads.artifact.size = [long]$size
        $lib.downloads.artifact.sha1 = $sha
        $newText = ($json | ConvertTo-Json -Depth 100)

        $bak = Backup-File $Path
        if (-not $bak) { Result @('STATUS=BACKUPFAIL'); exit 4 }
        $bakHash = Get-Hash $bak 'sha256'

        try {
            Write-Utf8NoBom $Path $newText
        } catch {
            Copy-Item -LiteralPath $bak -Destination $Path -Force
            Result @('STATUS=WRITEFAIL', ('DETAIL=' + $_.Exception.Message), ('BACKUP=' + $bak))
            exit 4
        }

        # Re-parse what actually landed. Anything off puts the backup back.
        $ok = $true
        $reason = ''
        $check = $null
        try {
            $check = [System.IO.File]::ReadAllText($Path) | ConvertFrom-Json
        } catch {
            $ok = $false; $reason = 'REPARSE_FAIL'
        }
        if ($ok -and -not $check.libraries) { $ok = $false; $reason = 'LIBRARIES_LOST' }
        if ($ok) {
            $hit = $null
            foreach ($l in $check.libraries) {
                if ($l.name -and $l.name -eq $wantName) { $hit = $l; break }
            }
            if (-not $hit) { $ok = $false; $reason = 'ENTRY_LOST' }
            elseif (-not $hit.downloads -or -not $hit.downloads.artifact) { $ok = $false; $reason = 'ARTIFACT_LOST' }
            elseif ([long]$hit.downloads.artifact.size -ne [long]$size) { $ok = $false; $reason = 'SIZE_NOT_APPLIED' }
            elseif ([string]$hit.downloads.artifact.sha1 -ne $sha) { $ok = $false; $reason = 'SHA1_NOT_APPLIED' }
        }
        if ($ok) {
            if (@($check.libraries).Count -ne $libs.Count) { $ok = $false; $reason = 'LIBRARY_COUNT_CHANGED' }
        }
        if (-not $ok) {
            Copy-Item -LiteralPath $bak -Destination $Path -Force
            $restored = ((Get-Hash $Path 'sha256') -eq $bakHash)
            Result @('STATUS=VALIDATEFAIL', ('DETAIL=' + $reason), ('RESTORED=' + $restored), ('BACKUP=' + $bak))
            exit 4
        }
        Result @(
            'STATUS=OK',
            ('ENTRY=' + $artifactPath),
            ('VIA=' + $matchedBy),
            ('SIZE=' + $size),
            ('SHA1=' + $sha),
            ('OLD_SIZE=' + $oldSize),
            ('OLD_SHA1=' + $oldSha),
            ('BACKUP=' + $bak)
        )
        exit 0
    }

    'manifest-check' {
        # Read-only: does the manifest already describe the jar on disk?
        if (-not $Path -or -not (Test-Path -LiteralPath $Path -PathType Leaf)) { Result @('STATUS=NOFILE'); exit 2 }
        if (-not $JarPath -or -not (Test-Path -LiteralPath $JarPath -PathType Leaf)) { Result @('STATUS=NOJAR'); exit 2 }
        $size = (Get-Item -LiteralPath $JarPath).Length
        $sha = Get-Hash $JarPath 'sha1'
        try { $json = [System.IO.File]::ReadAllText($Path) | ConvertFrom-Json } catch { Result @('STATUS=BADJSON'); exit 2 }
        $wantName = 'soar:' + $LibName + ':' + $LibVersion
        $hit = $null
        foreach ($l in $json.libraries) { if ($l.name -and $l.name -eq $wantName) { $hit = $l; break } }
        if (-not $hit) { Result @('STATUS=NOMATCH'); exit 2 }
        if (-not $hit.downloads -or -not $hit.downloads.artifact) { Result @('STATUS=NOSTRUCTURE'); exit 2 }
        if ([long]$hit.downloads.artifact.size -ne [long]$size) {
            Result @('STATUS=SIZE_MISMATCH', ('MANIFEST=' + $hit.downloads.artifact.size), ('REAL=' + $size))
            exit 2
        }
        if ([string]$hit.downloads.artifact.sha1 -ne $sha) {
            Result @('STATUS=SHA1_MISMATCH', ('MANIFEST=' + $hit.downloads.artifact.sha1), ('REAL=' + $sha))
            exit 2
        }
        Result @('STATUS=OK', ('SIZE=' + $size), ('SHA1=' + $sha))
        exit 0
    }

    'installer-sync' {
        # install.bat is a CP936 (GBK) file. Its Chinese renders correctly only in a
        # 936 console, and set /p reads Chinese paths correctly only there too, so the
        # file must never be re-encoded. Work on raw bytes and touch only the 40-hex
        # sha1 constants, which are pure ASCII.
        if (-not $Path -or -not (Test-Path -LiteralPath $Path -PathType Leaf)) { Result @('STATUS=NOFILE'); exit 2 }
        if (-not $Sha1 -or $Sha1 -notmatch '^[0-9a-fA-F]{40}$') { Result @('STATUS=BADSHA'); exit 2 }
        $want = $Sha1.ToLowerInvariant()
        $bytes = [System.IO.File]::ReadAllBytes($Path)
        if ($bytes.Length -ge 3 -and $bytes[0] -eq 0xEF -and $bytes[1] -eq 0xBB -and $bytes[2] -eq 0xBF) {
            Result @('STATUS=BOMFOUND', 'DETAIL=REFUSED_TO_WRITE'); exit 4
        }
        # Latin-1 maps bytes to chars 1:1, so every non-ASCII byte survives unchanged.
        $latin = [System.Text.Encoding]::GetEncoding(28591)
        $text = $latin.GetString($bytes)
        $found = [regex]::Matches($text, '[0-9a-f]{40}')
        if ($found.Count -eq 0) { Result @('STATUS=NOCONST', ('PATH=' + $Path)); exit 2 }
        $new = [regex]::Replace($text, '[0-9a-f]{40}', $want)
        if ($new -eq $text) { Result @('STATUS=UNCHANGED', ('SHA1=' + $want)); exit 0 }
        $newBytes = $latin.GetBytes($new)
        if ($newBytes.Length -ne $bytes.Length) { Result @('STATUS=VALIDATEFAIL', 'DETAIL=LENGTH_CHANGED'); exit 4 }
        $bak = Backup-File $Path
        if (-not $bak) { Result @('STATUS=BACKUPFAIL'); exit 4 }
        try {
            [System.IO.File]::WriteAllBytes($Path, $newBytes)
        } catch {
            Copy-Item -LiteralPath $bak -Destination $Path -Force
            Result @('STATUS=WRITEFAIL', ('DETAIL=' + $_.Exception.Message))
            exit 4
        }
        # Verify: the wanted sha1 is in, every byte outside the constants is unchanged,
        # CRLF count is unchanged, and the whole file still decodes as GBK cleanly.
        $backBytes = [System.IO.File]::ReadAllBytes($Path)
        $back = $latin.GetString($backBytes)
        $bad = ''
        if ($backBytes.Length -ne $bytes.Length) { $bad = 'LENGTH' }
        elseif ([regex]::Matches($back, [regex]::Escape($want)).Count -ne $found.Count) { $bad = 'MISSING_SHA1' }
        else {
            for ($i = 0; $i -lt $bytes.Length; $i++) {
                $inside = $false
                foreach ($m in $found) { if ($i -ge $m.Index -and $i -lt ($m.Index + 40)) { $inside = $true; break } }
                if (-not $inside -and $bytes[$i] -ne $backBytes[$i]) { $bad = 'BYTE_CHANGED'; break }
            }
        }
        if (-not $bad) {
            $crlfBefore = ([regex]::Matches($text, "`r`n")).Count
            $crlfAfter = ([regex]::Matches($back, "`r`n")).Count
            if ($crlfAfter -ne $crlfBefore) { $bad = 'CRLF_CHANGED' }
            elseif ([System.Text.Encoding]::GetEncoding(936).GetString($backBytes).Contains([string][char]0xFFFD)) { $bad = 'GBK_BROKEN' }
        }
        if ($bad) {
            Copy-Item -LiteralPath $bak -Destination $Path -Force
            Result @('STATUS=VALIDATEFAIL', ('DETAIL=REVERTED_' + $bad))
            exit 4
        }
        Result @('STATUS=OK', ('REPLACED=' + $found.Count), ('SHA1=' + $want), ('BACKUP=' + $bak))
        exit 0
    }

    'tail' {
        # Print the last N lines of a log whose encoding is not known in advance.
        # The build log used to be UTF-8 and is now GBK, so Get-Content guesses
        # wrong either way. Decode explicitly (BOM, then strict UTF-8, else cp936),
        # then re-encode to the console's own code page so cmd renders it correctly.
        if (-not $Path) { Result @('STATUS=NOPATH'); exit 2 }
        if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { Result @('STATUS=NOFILE'); exit 2 }
        if ($Tail -lt 1) { $Tail = 60 }
        try { $bytes = [System.IO.File]::ReadAllBytes($Path) } catch { Result @('STATUS=READFAIL', ('DETAIL=' + $_.Exception.Message)); exit 4 }
        $text = $null
        if ($bytes.Length -ge 3 -and $bytes[0] -eq 0xEF -and $bytes[1] -eq 0xBB -and $bytes[2] -eq 0xBF) {
            $text = (New-Object System.Text.UTF8Encoding($false)).GetString($bytes, 3, $bytes.Length - 3)
        } else {
            try { $text = (New-Object System.Text.UTF8Encoding($false, $true)).GetString($bytes) }
            catch { $text = [System.Text.Encoding]::GetEncoding(936).GetString($bytes) }
        }
        $all = $text -split "`r`n|`n"
        if ($all.Length -gt 0 -and $all[$all.Length - 1] -eq '') { $all = $all[0..($all.Length - 2)] }
        $start = 0
        if ($all.Length -gt $Tail) { $start = $all.Length - $Tail }
        $sb = New-Object System.Text.StringBuilder
        for ($i = $start; $i -lt $all.Length; $i++) {
            [void]$sb.Append($all[$i])
            [void]$sb.Append($CRLF)
        }
        $cp = [int][Console]::OutputEncoding.CodePage
        if ($cp -le 0) { $cp = 936 }
        $enc = [System.Text.Encoding]::GetEncoding($cp, [System.Text.EncoderFallback]::ReplacementFallback, [System.Text.DecoderFallback]::ReplacementFallback)
        $outBytes = $enc.GetBytes($sb.ToString())
        $stdout = [Console]::OpenStandardOutput()
        $stdout.Write($outBytes, 0, $outBytes.Length)
        $stdout.Flush()
        exit 0
    }
}
