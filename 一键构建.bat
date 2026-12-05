@echo off
rem 一键构建 + 缝合 + 部署 + 同步版本清单
rem 双击运行。构建期间不要开游戏。
setlocal enabledelayedexpansion
cd /d "%~dp0"

rem ---- 路径可用同名环境变量覆盖，不设则用下面默认值（换机器只改这里）----
if not defined SOAR_JDK8 set "SOAR_JDK8=C:\Program Files\Eclipse Adoptium\jdk-8.0.512.9-hotspot"
if not defined SOAR_PCL set "SOAR_PCL=G:\PCL II\minecraft\.minecraft"
if not defined SOAR_PKG set "SOAR_PKG=D:\Download\(11-6)SoarClient Custom\SoarClient-7.1.2-Full"

set "JAVA_HOME=%SOAR_JDK8%"
set "JAR=%JAVA_HOME%\bin\jar.exe"
set "GJAR=%SOAR_PCL%\libraries\soar\soarclient\7.1.2\soarclient-7.1.2.jar"
set "VJSON=%SOAR_PCL%\versions\1.8.9-SoarClient\1.8.9-SoarClient.json"
rem 分发包，也一起更新，方便重新打包发给别人
set "PKG=%SOAR_PKG%"
set "PKGJAR=%PKG%\libraries\soar\soarclient\7.1.2\soarclient-7.1.2.jar"
set "PKGJSON=%PKG%\versions\1.8.9-SoarClient\1.8.9-SoarClient.json"
set "PKGBAT=%PKG%\install.bat"
set "BUILT=%~dp0build\libs\SoarClient-Release.jar"
set "W=%~dp0_stitch"

if not exist "%JAVA_HOME%\bin\javac.exe" (
    echo [X] 找不到 JDK 8: %JAVA_HOME%
    goto end
)

rem 只看 javaw.exe。gradle 守护进程也是 java.exe，查 java.exe 会误判成游戏在跑。
rem 用 powershell 查进程，避免 MSYS 的 find.exe 抢 PATH
powershell -NoProfile -Command "if (Get-Process javaw -ErrorAction SilentlyContinue) { exit 1 } else { exit 0 }" >nul 2>&1
if errorlevel 1 (
    echo [!] 游戏还在跑。先完全退出游戏再运行本脚本。
    goto end
)

echo === 1/5 构建 ===
rem 改过 shader 后 build 里会留旧副本，不清掉会把旧文件打进包里
del /q "%~dp0build\resources\main\assets\minecraft\shaders\program\blurArea.fsh" 2>nul
del /q "%~dp0build\resources\main\assets\minecraft\shaders\program\blurArea.json" 2>nul
del /q "%~dp0build\resources\main\assets\minecraft\shaders\post\blurArea.json" 2>nul
call gradlew.bat build --offline > "%~dp0build\build.log" 2>&1
if errorlevel 1 (
    echo [X] 构建失败，日志末尾：
    powershell -NoProfile -Command "Get-Content '%~dp0build\build.log' -Tail 25"
    goto end
)
if not exist "%BUILT%" (
    echo [X] 没有产物: %BUILT%
    goto end
)

echo === 2/5 缝合 ===
if exist "%W%" rmdir /s /q "%W%"
mkdir "%W%\old"
mkdir "%W%\new"
pushd "%W%\old"
"%JAR%" xf "%GJAR%"
if errorlevel 1 (
    popd
    echo [X] 解包部署 jar 失败
    goto end
)
popd
pushd "%W%\new"
"%JAR%" xf "%BUILT%"
if errorlevel 1 (
    popd
    echo [X] 解包构建产物失败
    goto end
)
popd

rem 已下线的东西，旧包里还留着，必须显式删掉
set "O=%W%\old\me\eldodebug\soar"
del /q "%O%\management\mods\impl\FogBlurMod.class" 2>nul
del /q "%O%\management\mods\impl\MicaGlassMod.class" 2>nul
del /q "%O%\management\mods\impl\ChinaHatMod.class" 2>nul
del /q "%O%\management\mods\impl\HaloMod.class" 2>nul
del /q "%O%\management\mods\impl\AuroraWingsMod.class" 2>nul
del /q "%O%\management\mods\impl\HandOutlineMod.class" 2>nul
rem 告示牌文字裁剪：实现后确认 OptiFine 已自带同样逻辑，源码已删。
rem 但旧部署包里还留着这个 class，缝合时 xcopy 只覆盖不删除，会一直把它带下去。
del /q "%O%\injection\mixin\mixins\tileentity\MixinTileEntitySignRenderer.class" 2>nul
del /q "%O%\gui\mainmenu\impl\MicrosoftLoginScene*.class" 2>nul
del /q "%O%\management\account\microsoft\MicrosoftLoginWindow*.class" 2>nul
rem 内置浏览器：缺 CEF 运行库（200MB，源站下载已关停），功能整个删掉。
rem 旧部署包里这些 class 还在，缝合时 xcopy 只覆盖不删除，必须显式清掉。
del /q "%O%\mcef\*.class" 2>nul
rd /s /q "%O%\mcef" 2>nul
del /q "%O%\gui\GuiWebBrowser*.class" 2>nul
del /q "%O%\management\mods\impl\WebBrowserMod.class" 2>nul
del /q "%O%\management\download\file\*.*" 2>nul
rd /s /q "%O%\management\download\file" 2>nul
del /q "%W%\old\assets\minecraft\shaders\post\fogblur.json" 2>nul
del /q "%W%\old\assets\minecraft\shaders\post\mica.json" 2>nul
del /q "%W%\old\assets\minecraft\shaders\program\fogblur.fsh" 2>nul
del /q "%W%\old\assets\minecraft\shaders\program\fogblur.json" 2>nul
del /q "%W%\old\assets\minecraft\shaders\program\mica.fsh" 2>nul
del /q "%W%\old\assets\minecraft\shaders\program\mica.json" 2>nul

rem 源码目录已删但 build 里会留空目录，jar 会把它记进去，新包里就还带着空壳
rd /s /q "%W%\new\me\eldodebug\soar\mcef" 2>nul
rd /s /q "%W%\new\me\eldodebug\soar\management\download\file" 2>nul
rd /s /q "%W%\old\me\eldodebug\soar\mcef" 2>nul
rd /s /q "%W%\old\me\eldodebug\soar\management\download\file" 2>nul
xcopy /y /e /q /i "%W%\new\me\eldodebug" "%W%\old\me\eldodebug" >nul
xcopy /y /e /q /i "%W%\new\assets\minecraft" "%W%\old\assets\minecraft" >nul
copy /y "%W%\new\META-INF\MANIFEST.MF" "%W%\old\META-INF\MANIFEST.MF" >nul
copy /y "%W%\new\mixins.soar.json" "%W%\old\mixins.soar.json" >nul
copy /y "%W%\new\mixins.soar.refmap.json" "%W%\old\mixins.soar.refmap.json" >nul

pushd "%W%\old"
del /q "%W%\stitched.jar" 2>nul
"%JAR%" cfM "%W%\stitched.jar" .
if errorlevel 1 (
    popd
    echo [X] 打包失败
    goto end
)
popd

echo === 3/5 备份并部署 ===
rem 时间戳用 powershell 取，中文系统的 %DATE% 带「周二」前缀会把名字搞乱
for /f "usebackq delims=" %%t in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmmss"`) do set "TS=%%t"
if exist "%GJAR%.bak-%TS%" del /q "%GJAR%.bak-%TS%"
copy /y "%GJAR%" "%GJAR%.bak-%TS%" >nul
if errorlevel 1 (
    echo [X] 备份失败，未部署
    goto end
)
copy /y "%W%\stitched.jar" "%GJAR%" >nul
if errorlevel 1 (
    echo [X] 部署失败。备份在 %GJAR%.bak-%TS%
    goto end
)

echo === 4/5 同步版本清单 ===
for %%f in ("%GJAR%") do set "SZ=%%~zf"
for /f "usebackq delims=" %%h in (`powershell -NoProfile -Command "(Get-FileHash -Algorithm SHA1 '%GJAR%').Hash.ToLower()"`) do set "SHA=%%h"
echo size = %SZ%
echo sha1 = %SHA%
powershell -NoProfile -Command "$p='%VJSON%'; $l=[System.IO.File]::ReadAllLines($p); for($i=0;$i -lt $l.Count;$i++){ if($l[$i] -match 'soarclient-7\.1\.2\.jar\"'){ for($j=$i;$j -lt [Math]::Min($i+6,$l.Count);$j++){ if($l[$j] -match '\"size\"'){ $l[$j]=$l[$j] -replace '\d+','%SZ%' }; if($l[$j] -match '\"sha1\"'){ $l[$j]=$l[$j] -replace '[0-9a-f]{40}','%SHA%' } }; break } }; [System.IO.File]::WriteAllLines($p,$l)"
if errorlevel 1 echo [!] 版本清单没同步上，手动改 size/sha1 为上面两个值

echo === 5/5 同步分发包 ===
rem 分发包路径里有 (11-6) 的右括号，放进 if 的括号块会提前截断，改成 goto
if not exist "%PKG%" goto NOPKG
copy /y "%GJAR%" "%PKGJAR%" >nul
if errorlevel 1 (
    echo [!] 分发包 jar 没拷成，跳过后续
    goto end
)
powershell -NoProfile -Command "$p='%PKGJSON%'; $l=[System.IO.File]::ReadAllLines($p); for($i=0;$i -lt $l.Count;$i++){ if($l[$i] -match 'soarclient-7\.1\.2\.jar\"'){ for($j=$i;$j -lt [Math]::Min($i+6,$l.Count);$j++){ if($l[$j] -match '\"size\"'){ $l[$j]=$l[$j] -replace '\d+','%SZ%' }; if($l[$j] -match '\"sha1\"'){ $l[$j]=$l[$j] -replace '[0-9a-f]{40}','%SHA%' } }; break } }; [System.IO.File]::WriteAllLines($p,$l)"
if errorlevel 1 echo [!] 分发包版本清单没同步上
powershell -NoProfile -Command "$p='%PKGBAT%'; $s=[System.IO.File]::ReadAllText($p); $s=$s -replace '[0-9a-f]{40}','%SHA%'; [System.IO.File]::WriteAllText($p,$s)"
if errorlevel 1 echo [!] 分发包 install.bat 校验值没同步上
echo 分发包已更新
goto end

:NOPKG
echo [!] 没有分发包目录，跳过: %PKG%

:end
echo.
pause
endlocal
