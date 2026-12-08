@echo off
rem ============================================================
rem  SoarClient-Custom 构建工具 / Build tool
rem
rem  流程: 源码构建 - 产物缝合 - 部署到 Minecraft - 同步版本清单
rem  Pipeline: build - stitch - deploy - sync manifest
rem
rem  路径来自 build-config.ini (首次运行生成, 不进 Git)。
rem  All paths come from build-config.ini (created on first run, not in Git).
rem
rem  环境变量覆盖 / env overrides:
rem    SOAR_JDK8  SOAR_MC_DIR  SOAR_VERSION  SOAR_LIB_NAME
rem    SOAR_LIB_VERSION  SOAR_PKG  SOAR_BUILD_ACTION
rem
rem  无人值守 / unattended: 设 SOAR_BUILD_ACTION=<菜单编号>, 执行完直接退出。
rem  Set SOAR_BUILD_ACTION=<menu number> to run once and exit.
rem
rem  两条纪律 / two rules:
rem  1. 延迟展开全程关闭。路径里带 ! 时, !变量! 写法会吃掉字符。
rem     Delayed expansion is OFF: a path containing ! would be mangled by it.
rem  2. 哈希、进程识别、JSON 读写全部交给 tools\soar-helper.ps1。
rem     Batch never builds or parses JSON itself; the helper does it.
rem ============================================================
setlocal DisableDelayedExpansion
set "EMPTYREAD=0"
set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"
cd /d "%ROOT%"
set "CFG=%ROOT%\build-config.ini"
set "LOGDIR=%ROOT%\logs"
set "STITCH=%ROOT%\_stitch"
set "BUILT=%ROOT%\build\libs\SoarClient-Release.jar"
set "BLDLOG=%ROOT%\build\build.log"
set "HELPER=%ROOT%\tools\soar-helper.ps1"
set "PSOUT=%TEMP%\soar-helper.out"

rem 派生变量全部先清空, 否则上一次的值会残留。
rem Clear every derived variable first, or stale values survive.
call :clear_env

if not exist "%LOGDIR%" mkdir "%LOGDIR%" >nul 2>nul

if not exist "%HELPER%" goto no_helper

rem 环境变量优先于 ini: 先存起来, 读完 ini 再盖回去。
rem Env wins over ini: stash now, re-apply after loading ini.
if defined SOAR_JDK8 set "_ENV_JDK8=%SOAR_JDK8%"
if defined SOAR_MC_DIR set "_ENV_MC_DIR=%SOAR_MC_DIR%"
if defined SOAR_VERSION set "_ENV_VERSION=%SOAR_VERSION%"
if defined SOAR_LIB_NAME set "_ENV_LIB_NAME=%SOAR_LIB_NAME%"
if defined SOAR_LIB_VERSION set "_ENV_LIB_VERSION=%SOAR_LIB_VERSION%"
if defined SOAR_PKG set "_ENV_PKG=%SOAR_PKG%"

if not exist "%CFG%" call :first_run
if not exist "%CFG%" goto no_cfg
call :load_config
call :derive_paths

if defined SOAR_BUILD_ACTION set "SEL=%SOAR_BUILD_ACTION%"
if defined SEL goto dispatch

:menu
cls
echo ============================================================
echo   SoarClient-Custom 构建工具 / build tool
echo ============================================================
echo   JDK 8      : %SOAR_JDK8%
echo   Minecraft  : %SOAR_MC_DIR%
echo   版本名     : %SOAR_VERSION%
echo   库坐标     : soar:%SOAR_LIB_NAME%:%SOAR_LIB_VERSION%
echo   分发包     : %SOAR_PKG%
echo ------------------------------------------------------------
echo   1. 完整构建并部署 / full build and deploy
echo   2. 仅构建 JAR      / build only
echo   3. 仅部署已构建产物 / deploy only
echo   4. 清理构建缓存    / clean build cache
echo   5. 检查构建环境    / check environment
echo   6. 修改构建配置    / edit configuration
echo   7. 查看最近构建日志 / view last log
echo   0. 退出            / exit
echo ------------------------------------------------------------
set "SEL="
set /p "SEL=请输入编号后回车 / enter a number: "
if defined SEL goto dispatch
rem 读不到输入(管道或 EOF)时会一直回到菜单, 计次退出避免死循环。
rem On EOF the read yields nothing and the menu would loop forever.
set /a EMPTYREAD+=1
if %EMPTYREAD% GEQ 3 goto end
goto menu

:dispatch
if "%SEL%"=="1" goto action_full
if "%SEL%"=="2" goto action_build_only
if "%SEL%"=="3" goto action_deploy_only
if "%SEL%"=="4" goto action_clean
if "%SEL%"=="5" goto action_env
if "%SEL%"=="6" goto action_config
if "%SEL%"=="7" goto action_lastlog
if "%SEL%"=="0" goto end
echo [warn] 没有这个编号 / unknown choice: %SEL%
set "SEL="
if defined SOAR_BUILD_ACTION goto end
goto menu

rem ============================================================
rem  1) 完整构建并部署 / full pipeline
rem ============================================================
:action_full
call :new_log full
call :check_env
if errorlevel 1 goto fail_env
call :check_game_running
if errorlevel 1 goto fail_game
call :do_ensure_version
if errorlevel 1 goto fail_deploy
call :do_build
if errorlevel 1 goto fail_build
call :do_stitch
if errorlevel 1 goto fail_stitch
call :do_deploy
if errorlevel 1 goto fail_deploy
call :do_verify
if errorlevel 1 goto fail_verify
call :optifine_hint
call :do_sync_manifest
call :do_sync_package
call :summary
goto after_action

rem ============================================================
rem  2) 仅构建 JAR / build only
rem ============================================================
:action_build_only
call :new_log build
call :check_env
if errorlevel 1 goto fail_env
call :check_game_running
if errorlevel 1 goto fail_game
call :do_build
if errorlevel 1 goto fail_build
echo.
echo 构建成功 / build ok
echo 产物 / output : %BUILT%
echo SHA-256      : %SHA256%
call :logwrite "产物    : %BUILT%"
call :logwrite "SHA-256 : %SHA256%"
call :logwrite "结果    : 成功 (仅构建)"
goto after_action

rem ============================================================
rem  3) 仅部署 / deploy only
rem ============================================================
:action_deploy_only
call :new_log deploy
call :check_env
if errorlevel 1 goto fail_env
call :check_game_running
if errorlevel 1 goto fail_game
if not exist "%BUILT%" goto deploy_noprod
call :do_ensure_version
if errorlevel 1 goto fail_deploy
call :do_stitch
if errorlevel 1 goto fail_stitch
call :do_deploy
if errorlevel 1 goto fail_deploy
call :do_verify
if errorlevel 1 goto fail_verify
call :optifine_hint
call :do_sync_manifest
call :do_sync_package
call :summary
goto after_action

:deploy_noprod
echo [X] 没有构建产物 / no build output: %BUILT%
echo     先跑菜单 2 / run menu 2 first.
call :logwrite "结果    : 失败 (没有构建产物)"
goto after_action

rem ============================================================
rem  4) 清理 / clean
rem ============================================================
:action_clean
echo 将删除 / will delete:
echo   %ROOT%\build
echo   %STITCH%
echo   %ROOT%\.gradle
echo.
echo 只删这三个本项目目录, 不碰 .minecraft、存档和其他版本。
echo Only these three project folders; .minecraft, saves and other
echo versions are never touched.
echo 注意: .gradle 删掉后下次构建要重新解压依赖, 会明显变慢。
echo Note: deleting .gradle forces a slow dependency re-unpack next build.
set "YN="
set /p "YN=确认清理? / confirm (y/N): "
if /i not "%YN%"=="y" goto clean_cancel
if exist "%ROOT%\build" rd /s /q "%ROOT%\build"
if exist "%STITCH%" rd /s /q "%STITCH%"
if exist "%ROOT%\.gradle" rd /s /q "%ROOT%\.gradle"
set "CLFAIL="
if exist "%ROOT%\build" set "CLFAIL=1"
if exist "%STITCH%" set "CLFAIL=1"
if defined CLFAIL goto clean_fail
echo 已清理 / cleaned.
goto after_action

:clean_cancel
echo 已取消, 什么都没删 / cancelled, nothing deleted.
goto after_action

:clean_fail
echo [warn] 有目录没删掉, 可能被其他程序占用。
echo [warn] some folder survived, likely held by another program.
call :logwrite "清理: 部分目录删除失败"
goto after_action

rem ============================================================
rem  5) 环境检查 / check env
rem ============================================================
:action_env
call :check_env
echo.
if defined SOAR_BUILD_ACTION goto end
set "ANY="
set /p "ANY=按回车返回菜单 / enter to continue: "
goto menu

rem ============================================================
rem  6) 改配置 / edit config
rem ============================================================
:action_config
call :prompt_config
call :save_config
call :load_config
call :derive_paths
echo 已保存 / saved: %CFG%
echo.
if defined SOAR_BUILD_ACTION goto end
set "ANY="
set /p "ANY=按回车返回菜单 / enter to continue: "
goto menu

rem ============================================================
rem  7) 看日志 / view last log
rem ============================================================
:action_lastlog
set "LASTLOG="
rem 用 dir 按时间倒排取第一行, 不用 PowerShell 管道: 批处理里 ^| 会被解析坏。
rem Use dir ordered newest-first: a PowerShell pipe inside for/f breaks in batch.
for /f "delims=" %%f in ('dir /b /o-d "%LOGDIR%\*.log" 2^>nul') do if not defined LASTLOG set "LASTLOG=%LOGDIR%\%%f"
if not defined LASTLOG goto lastlog_none
echo 日志 / log: %LASTLOG%
echo ------------------------------------------------------------
rem 日志编码随批处理变过 (旧 UTF-8, 新 GBK), 交给 helper 自动识别后按控制台代码页输出。
rem The log encoding changed with the batch file (old UTF-8, now GBK); helper detects it
rem and re-encodes to the console code page so cmd renders it correctly.
powershell -NoProfile -ExecutionPolicy Bypass -File "%HELPER%" -Action tail -Path "%LASTLOG%" -Tail 60
if errorlevel 1 echo [warn] 日志读不出来 / could not read the log.
echo ------------------------------------------------------------
goto lastlog_done

:lastlog_none
echo [warn] 还没有构建日志 / no log yet.

:lastlog_done
if defined SOAR_BUILD_ACTION goto end
set "ANY="
set /p "ANY=按回车返回菜单 / enter to continue: "
goto menu

:after_action
if defined SOAR_BUILD_ACTION goto end
echo.
set "ANY="
set /p "ANY=按回车返回菜单 / enter to continue: "
goto menu


rem ============================================================
rem  清空派生变量 / clear derived variables
rem  问题③: 原先只清 7 个, LIBDIR 与 PKGDIR 从未清,
rem  改配置后仍会用上一次的部署目录。这里全清。
rem  Originally only 7 names were cleared; LIBDIR and PKGDIR never were,
rem  so a config change kept deploying to the previous folder.
rem ============================================================
:clear_env
set "JAVA_HOME="
set "JAREXE="
set "JAVACEXE="
set "JAVAEXE="
set "GAMEDIR="
set "VJSON="
set "VJAR="
set "LIBDIR="
set "LIBJAR="
set "PKGDIR="
set "PKGJAR="
set "PKGJSON="
set "PKGBAT="
set "DEPLOYED_SIZE="
set "SHA1="
set "SHA256="
set "HSHA1="
set "HSHA256="
set "ENTRIES="
set "ROLLBACK="
set "LASTLOG="
set "LOG="
goto :eof

rem ============================================================
rem  路径推导 / derive paths
rem ============================================================
:derive_paths
call :clear_env
rem 括号块里的 %VAR% 在解析时就展开了, 上一步刚设的值读不到, 所以逐行写。
rem %VAR% inside a block expands at parse time and misses values set in that same
rem block, so every assignment gets its own line.
if not defined SOAR_JDK8 goto dp_mc
set "JAVA_HOME=%SOAR_JDK8%"
set "JAREXE=%SOAR_JDK8%\bin\jar.exe"
set "JAVACEXE=%SOAR_JDK8%\bin\javac.exe"
set "JAVAEXE=%SOAR_JDK8%\bin\java.exe"
:dp_mc
if not defined SOAR_MC_DIR goto dp_pkg
set "GAMEDIR=%SOAR_MC_DIR%\versions\%SOAR_VERSION%"
set "VJSON=%GAMEDIR%\%SOAR_VERSION%.json"
set "VJAR=%GAMEDIR%\%SOAR_VERSION%.jar"
set "LIBDIR=%SOAR_MC_DIR%\libraries\soar\%SOAR_LIB_NAME%\%SOAR_LIB_VERSION%"
set "LIBJAR=%LIBDIR%\%SOAR_LIB_NAME%-%SOAR_LIB_VERSION%.jar"
:dp_pkg
if not defined SOAR_PKG goto :eof
set "PKGDIR=%SOAR_PKG%"
set "PKGJAR=%PKGDIR%\libraries\soar\%SOAR_LIB_NAME%\%SOAR_LIB_VERSION%\%SOAR_LIB_NAME%-%SOAR_LIB_VERSION%.jar"
set "PKGJSON=%PKGDIR%\versions\%SOAR_VERSION%\%SOAR_VERSION%.json"
set "PKGBAT=%PKGDIR%\install.bat"
goto :eof

rem ============================================================
rem  配置读写 / config
rem ============================================================
:load_config
set "SOAR_JDK8="
set "SOAR_MC_DIR="
set "SOAR_VERSION="
set "SOAR_LIB_NAME="
set "SOAR_LIB_VERSION="
set "SOAR_PKG="
for /f "usebackq eol=# tokens=1,* delims==" %%a in ("%CFG%") do (
    if not "%%a"=="" if not "%%b"=="" set "%%a=%%b"
)
if not defined SOAR_LIB_NAME set "SOAR_LIB_NAME=soarclient"
if not defined SOAR_LIB_VERSION set "SOAR_LIB_VERSION=7.1.2"
if not defined SOAR_VERSION set "SOAR_VERSION=1.8.9-SoarClient"
rem 环境变量重新盖回来 / re-apply env overrides
if defined _ENV_JDK8 set "SOAR_JDK8=%_ENV_JDK8%"
if defined _ENV_MC_DIR set "SOAR_MC_DIR=%_ENV_MC_DIR%"
if defined _ENV_VERSION set "SOAR_VERSION=%_ENV_VERSION%"
if defined _ENV_LIB_NAME set "SOAR_LIB_NAME=%_ENV_LIB_NAME%"
if defined _ENV_LIB_VERSION set "SOAR_LIB_VERSION=%_ENV_LIB_VERSION%"
if defined _ENV_PKG set "SOAR_PKG=%_ENV_PKG%"
goto :eof

:save_config
> "%CFG%" echo # SoarClient-Custom 构建配置 / build config
>> "%CFG%" echo # 只对这台机器有效, 不要提交到 Git。
>> "%CFG%" echo # Machine-local only. Never commit this file. #
>> "%CFG%" echo.
>> "%CFG%" echo # JDK 8 根目录, 必须含 bin\javac.exe / JDK 8 root, must contain bin\javac.exe
>> "%CFG%" echo SOAR_JDK8=%SOAR_JDK8%
>> "%CFG%" echo.
>> "%CFG%" echo # Minecraft 目录, 即含 versions 与 libraries 的那一层
>> "%CFG%" echo # The folder that holds versions\ and libraries\
>> "%CFG%" echo SOAR_MC_DIR=%SOAR_MC_DIR%
>> "%CFG%" echo.
>> "%CFG%" echo # versions 下的版本名, 同时也是版本 json 的文件名
>> "%CFG%" echo # Version name, also the json file name under versions\
>> "%CFG%" echo SOAR_VERSION=%SOAR_VERSION%
>> "%CFG%" echo.
>> "%CFG%" echo # 客户端 jar 在 libraries 里的坐标, 见版本 json 的 soar:* 条目
>> "%CFG%" echo # Library coordinates, see the soar:* entries in the version json
>> "%CFG%" echo SOAR_LIB_NAME=%SOAR_LIB_NAME%
>> "%CFG%" echo SOAR_LIB_VERSION=%SOAR_LIB_VERSION%
>> "%CFG%" echo.
>> "%CFG%" echo # 分发包目录, 可选, 留空跳过同步
>> "%CFG%" echo # Release package folder, optional, empty means skip
>> "%CFG%" echo SOAR_PKG=%SOAR_PKG%
goto :eof

:prompt_config
echo 直接回车表示保留当前值 / press enter to keep the current value.
echo.
set "TMPV="
set /p "TMPV=JDK 8 根目录 / JDK 8 root [%SOAR_JDK8%]: "
if defined TMPV set "SOAR_JDK8=%TMPV%"
set "TMPV="
set /p "TMPV=Minecraft 目录 / Minecraft folder [%SOAR_MC_DIR%]: "
if defined TMPV set "SOAR_MC_DIR=%TMPV%"
set "TMPV="
set /p "TMPV=版本名 / version name [%SOAR_VERSION%]: "
if defined TMPV set "SOAR_VERSION=%TMPV%"
set "TMPV="
set /p "TMPV=客户端库名 / library name [%SOAR_LIB_NAME%]: "
if defined TMPV set "SOAR_LIB_NAME=%TMPV%"
set "TMPV="
set /p "TMPV=客户端库版本 / library version [%SOAR_LIB_VERSION%]: "
if defined TMPV set "SOAR_LIB_VERSION=%TMPV%"
set "TMPV="
set /p "TMPV=分发包目录 / release package folder, can be empty [%SOAR_PKG%]: "
if defined TMPV set "SOAR_PKG=%TMPV%"
goto :eof

rem ============================================================
rem  首次运行 / first run
rem ============================================================
:first_run
echo ============================================================
echo   首次运行, 还没有 build-config.ini
echo   First run, no build-config.ini yet
echo ============================================================
echo.
call :detect_jdk
call :detect_mcdir
if not defined SOAR_VERSION set "SOAR_VERSION=1.8.9-SoarClient"
if not defined SOAR_LIB_NAME set "SOAR_LIB_NAME=soarclient"
if not defined SOAR_LIB_VERSION set "SOAR_LIB_VERSION=7.1.2"
if defined SOAR_BUILD_ACTION goto first_run_silent
call :prompt_config
:first_run_silent
call :save_config
echo.
echo 已生成 / created: %CFG%
echo 下次可直接编辑这个文件, 或再次运行选 6 修改。
echo Edit that file directly, or run again and pick 6.
echo.
goto :eof

rem 只在系统常见位置找 JDK 8, 不写死盘符。
rem Only the usual install locations, no hard-coded drive.
:detect_jdk
if defined SOAR_JDK8 if exist "%SOAR_JDK8%\bin\javac.exe" goto :eof
set "SOAR_JDK8="
for /d %%d in ("%ProgramFiles%\Eclipse Adoptium\jdk-8*") do if not defined SOAR_JDK8 set "SOAR_JDK8=%%d"
for /d %%d in ("%ProgramFiles%\Java\jdk1.8*") do if not defined SOAR_JDK8 set "SOAR_JDK8=%%d"
for /d %%d in ("%ProgramFiles(x86)%\Java\jdk1.8*") do if not defined SOAR_JDK8 set "SOAR_JDK8=%%d"
if defined SOAR_JDK8 if not exist "%SOAR_JDK8%\bin\javac.exe" set "SOAR_JDK8="
goto :eof

:detect_mcdir
if defined SOAR_MC_DIR if exist "%SOAR_MC_DIR%\versions" goto :eof
set "SOAR_MC_DIR="
if exist "%APPDATA%\.minecraft\versions" set "SOAR_MC_DIR=%APPDATA%\.minecraft"
goto :eof

rem ============================================================
rem  日志 / logging
rem  %DATE% 在中文系统带「周二」前缀, 时间戳一律用 PowerShell。
rem  %DATE% carries a localized weekday prefix, so use PowerShell.
rem ============================================================
:new_log
set "TS="
for /f "usebackq delims=" %%t in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmmss"`) do if not defined TS set "TS=%%t"
if not defined TS set "TS=unknown"
set "LOG=%LOGDIR%\build-%TS%.log"
set "GITSHA="
for /f "delims=" %%g in ('git rev-parse --short HEAD 2^>nul') do if not defined GITSHA set "GITSHA=%%g"
if not defined GITSHA set "GITSHA=unknown"
> "%LOG%" echo ==== SoarClient-Custom 构建日志 / build log ====
>> "%LOG%" echo 开始时间 / started : %TS%
>> "%LOG%" echo 动作     / action  : %~1
>> "%LOG%" echo Git 提交 / commit  : %GITSHA%
>> "%LOG%" echo 工作目录 / workdir : %ROOT%
>> "%LOG%" echo 配置文件 / config  : %CFG%
>> "%LOG%" echo JDK 8               : %SOAR_JDK8%
>> "%LOG%" echo Minecraft           : %SOAR_MC_DIR%
>> "%LOG%" echo 版本名   / version : %SOAR_VERSION%
>> "%LOG%" echo 部署目标 / target  : %LIBJAR%
>> "%LOG%" echo.
if exist "%JAVAEXE%" (
    for /f "usebackq delims=" %%v in (`"%JAVAEXE%" -version 2^>^&1`) do >> "%LOG%" echo(%%v
)
>> "%LOG%" echo.
echo 日志 / log: %LOG%
goto :eof

:logwrite
if defined LOG >> "%LOG%" echo %~1
goto :eof


rem ============================================================
rem  helper 调用 / helper call wrappers
rem  helper 把结果写成 KEY=VALUE 文件, bat 只读文件, 不解析自由文本。
rem  The helper writes KEY=VALUE; batch only reads that file.
rem ============================================================
:h_hash
rem  %1 = 文件, %2 = sha1|sha256
set "H_STATUS="
set "H_HASH="
del /q "%PSOUT%" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%HELPER%" -Action hash -Path "%~1" -Algorithm %~2 -OutFile "%PSOUT%" >nul 2>nul
set "H_RC=%ERRORLEVEL%"
if exist "%PSOUT%" for /f "usebackq tokens=1,* delims==" %%a in ("%PSOUT%") do set "H_%%a=%%b"
del /q "%PSOUT%" 2>nul
goto :eof

:h_jar
rem  %1 = jar 路径
set "H_STATUS="
set "H_SIZE="
set "H_SHA1="
set "H_ENTRIES="
set "H_MIXINS="
set "H_REFMAP="
set "H_LICENSE="
del /q "%PSOUT%" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%HELPER%" -Action jar-info -Path "%~1" -OutFile "%PSOUT%" >nul 2>nul
set "H_RC=%ERRORLEVEL%"
if exist "%PSOUT%" for /f "usebackq tokens=1,* delims==" %%a in ("%PSOUT%") do set "H_%%a=%%b"
del /q "%PSOUT%" 2>nul
goto :eof

:h_manifest_sync
rem  %1 = 版本 json, %2 = jar
set "H_STATUS="
del /q "%PSOUT%" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%HELPER%" -Action manifest-sync -Path "%~1" -JarPath "%~2" -LibName "%SOAR_LIB_NAME%" -LibVersion "%SOAR_LIB_VERSION%" -OutFile "%PSOUT%" >nul 2>nul
set "H_RC=%ERRORLEVEL%"
if exist "%PSOUT%" for /f "usebackq tokens=1,* delims==" %%a in ("%PSOUT%") do set "H_%%a=%%b"
del /q "%PSOUT%" 2>nul
goto :eof

:h_installer_sync
rem  %1 = install.bat 路径
set "H_STATUS="
del /q "%PSOUT%" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%HELPER%" -Action installer-sync -Path "%~1" -Sha1 "%SHA1%" -OutFile "%PSOUT%" >nul 2>nul
set "H_RC=%ERRORLEVEL%"
if exist "%PSOUT%" for /f "usebackq tokens=1,* delims==" %%a in ("%PSOUT%") do set "H_%%a=%%b"
del /q "%PSOUT%" 2>nul
goto :eof

rem ============================================================
rem  环境检测 / environment checks
rem ============================================================
:check_env
set "ENVOK=1"
echo --- 环境检测 / environment ---

if not defined SOAR_JDK8 goto env_no_jdk
if not exist "%JAVACEXE%" goto env_bad_jdk
set "JVMAJOR="
"%JAVAEXE%" -version 2> "%TEMP%\soar-javaver.txt"
for /f "tokens=3" %%v in ('findstr /i "version" "%TEMP%\soar-javaver.txt" 2^>nul') do if not defined JVMAJOR set "JVMAJOR=%%~v"
del /q "%TEMP%\soar-javaver.txt" 2>nul
if not defined JVMAJOR goto env_bad_java
echo %JVMAJOR% | findstr /b /c:"1.8" >nul
if errorlevel 1 goto env_wrong_java
echo [OK] JDK 8: %SOAR_JDK8% (java %JVMAJOR%)
goto env_gradle

:env_no_jdk
echo [X] 没有配置 JDK 8 路径 / no JDK 8 configured.
echo     菜单 6 填入 JDK 8 根目录 / set it in menu 6, e.g.
echo     C:\Program Files\Eclipse Adoptium\jdk-8.0.512.9-hotspot
set "ENVOK=0"
goto env_gradle

:env_bad_jdk
echo [X] JDK 8 路径不对 / bad JDK path, missing: %JAVACEXE%
set "ENVOK=0"
goto env_gradle

:env_bad_java
echo [X] 无法执行 / cannot run: %JAVAEXE% -version
set "ENVOK=0"
goto env_gradle

:env_wrong_java
echo [X] 需要 JDK 8, 当前是 %JVMAJOR% / needs JDK 8, found %JVMAJOR%.
echo     Gradle 4.7 在更高版本上起不来 / Gradle 4.7 cannot start on newer JDKs.
set "ENVOK=0"

:env_gradle
if not exist "%ROOT%\gradlew.bat" goto env_no_gradle
echo [OK] Gradle wrapper: %ROOT%\gradlew.bat
goto env_libs

:env_no_gradle
echo [X] 缺少 gradlew.bat, 确认当前目录是项目根目录。
echo [X] gradlew.bat missing, make sure this is the project root.
set "ENVOK=0"

:env_libs
if not exist "%ROOT%\libs" goto env_no_libs
set "LIBCNT=0"
for %%f in ("%ROOT%\libs\*.jar") do set /a LIBCNT+=1
if "%LIBCNT%"=="0" goto env_empty_libs
echo [OK] libs\ 下 %LIBCNT% 个 jar / %LIBCNT% jars in libs\
goto env_mc

:env_no_libs
echo [X] 缺少 libs\ 目录, build.gradle 依赖这里的 jar。
echo [X] libs\ missing; build.gradle needs those jars.
set "ENVOK=0"
goto env_mc

:env_empty_libs
echo [X] libs\ 里没有 jar, 构建会失败 / no jar in libs\, build would fail.
set "ENVOK=0"

:env_mc
if not defined SOAR_MC_DIR goto env_no_mc
if not exist "%SOAR_MC_DIR%" goto env_bad_mc
echo [OK] Minecraft: %SOAR_MC_DIR%
goto env_version

:env_no_mc
echo [X] 没有配置 Minecraft 目录 / no Minecraft folder configured.
echo     菜单 6 填入含 versions 与 libraries 的那一层。
set "ENVOK=0"
goto env_summary

:env_bad_mc
echo [X] Minecraft 目录不存在 / folder missing: %SOAR_MC_DIR%
set "ENVOK=0"
goto env_summary

:env_version
if not exist "%GAMEDIR%" goto env_novdir
if not exist "%VJSON%" goto env_nojson
echo [OK] 版本清单 / manifest: %VJSON%
set "WPROBE=%GAMEDIR%\.soar-write-test"
> "%WPROBE%" echo probe 2>nul
if not exist "%WPROBE%" goto env_readonly
del /q "%WPROBE%" 2>nul
echo [OK] 版本目录可写 / version folder writable
goto env_libdir

:env_novdir
echo [warn] 版本目录不存在, 部署时会创建 / version folder missing, will create.
goto env_libdir

:env_nojson
echo [warn] 版本清单缺失 / manifest missing: %VJSON%
echo        部署时会尝试从分发包补一份 / deploy will copy one from the package.
goto env_libdir

:env_libdir
if defined LIBDIR if exist "%LIBDIR%" echo [OK] 部署目录 / deploy folder: %LIBDIR%
if defined LIBDIR if not exist "%LIBDIR%" echo [warn] 部署目录不存在, 会自动创建 / will be created: %LIBDIR%
goto env_summary

:env_readonly
echo [X] 版本目录不可写 / version folder not writable: %GAMEDIR%
echo     检查是否只读或被启动器占用 / check read-only flag or launcher lock.
set "ENVOK=0"

:env_summary
if "%ENVOK%"=="1" goto env_pass
echo.
echo --- 环境检测未通过 / environment check failed, nothing was changed ---
if defined LOG call :logwrite "环境检测: 未通过"
exit /b 1

:env_pass
echo --- 环境检测通过 / environment check passed ---
if defined LOG call :logwrite "环境检测: 通过"
exit /b 0

rem ============================================================
rem  游戏是否在运行 / is the game running
rem  问题②: 原先只查 javaw.exe, 任何 Java 图形程序都会被当成游戏。
rem  现在读命令行, 必须带 Minecraft 启动特征才算。
rem  Old version only looked for javaw.exe, so any Java GUI app blocked the
rem  deploy. Now the command line must actually look like a Minecraft launch.
rem ============================================================
:check_game_running
set "H_STATUS="
set "H_COUNT="
set "H_PID0="
del /q "%PSOUT%" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%HELPER%" -Action mc-process -OutFile "%PSOUT%" >nul 2>nul
set "G_RC=%ERRORLEVEL%"
if exist "%PSOUT%" for /f "usebackq tokens=1,* delims==" %%a in ("%PSOUT%") do set "H_%%a=%%b"
del /q "%PSOUT%" 2>nul
if "%H_STATUS%"=="RUNNING" goto game_running
if "%H_STATUS%"=="UNKNOWN" goto game_unknown
if "%H_STATUS%"=="OTHER_JAVA" echo [OK] 游戏未运行 / game not running (其他 Java 进程 %H_COUNT% 个, 与本项目无关 / %H_COUNT% unrelated java).
if "%H_STATUS%"=="NONE" echo [OK] 游戏未运行 / game not running
if not defined H_STATUS echo [OK] 游戏未运行 / game not running
exit /b 0

:game_running
echo [X] 游戏还在运行, 请完全退出后再试 / the game is still running, close it first.
if defined H_PID0 echo     %H_PID0%
echo     部署要先替换 jar, 游戏占着文件会失败。
echo     The jar gets replaced on deploy; an open game blocks that.
if defined LOG call :logwrite "中止: 游戏仍在运行"
exit /b 1

:game_unknown
echo [warn] 检测不到 Java 进程的命令行 / could not read java command lines.
echo        可能是权限不足。继续部署, 若失败请手动确认游戏已关闭。
echo        Possibly a permissions issue. Continuing; close the game if deploy fails.
exit /b 0


rem ============================================================
rem  确保版本目录与清单存在 / ensure version folder and manifest
rem ============================================================
:do_ensure_version
if exist "%VJSON%" (
    call :logwrite "版本清单已存在 / manifest present"
    exit /b 0
)
echo [warn] 缺少版本清单 / manifest missing: %VJSON%
call :logwrite "缺少版本清单, 尝试补齐"
if not exist "%GAMEDIR%" (
    mkdir "%GAMEDIR%" >nul 2>nul
    if exist "%GAMEDIR%" echo [..] 已创建版本目录 / created version folder
)
if defined PKGJSON if exist "%PKGJSON%" (
    copy /y "%PKGJSON%" "%VJSON%" >nul
    if exist "%VJSON%" (
        echo [OK] 已从分发包复制版本清单 / copied manifest from package
        call :logwrite "已从分发包复制版本清单"
        exit /b 0
    )
)
echo [X] 无法自动生成版本清单 / cannot create the manifest.
echo     手工准备 %VJSON%, 或在菜单 6 把分发包目录指向含 versions 的那一层。
echo     Prepare it by hand, or point the package folder at the right place.
call :logwrite "失败: 无法生成版本清单"
exit /b 1

rem ============================================================
rem  构建 / build
rem ============================================================
:do_build
echo === 构建 / build ===
call :logwrite "---- 构建 ----"
call :logwrite "命令: gradlew.bat build --offline"
rem Gradle 的 processResources 只增量覆盖、不删旧文件。
rem 源码里已删的资源必须在这里先清掉, 否则会残留进 jar。
rem processResources only overwrites, it never deletes; purge removed assets.
del /q "%ROOT%\build\resources\main\assets\minecraft\shaders\program\blurArea.fsh" 2>nul
del /q "%ROOT%\build\resources\main\assets\minecraft\shaders\program\blurArea.json" 2>nul
del /q "%ROOT%\build\resources\main\assets\minecraft\shaders\post\blurArea.json" 2>nul
if exist "%ROOT%\build\resources\main\assets\minecraft\soar\mechvibes" rd /s /q "%ROOT%\build\resources\main\assets\minecraft\soar\mechvibes"
call gradlew.bat build --offline > "%BLDLOG%" 2>&1
if errorlevel 1 goto build_failed
if not exist "%BUILT%" goto build_noprod
call :h_hash "%BUILT%" sha256
set "SHA256=%H_HASH%"
if not defined SHA256 set "SHA256=unknown"
for %%f in ("%BUILT%") do set "BUILTSIZE=%%~zf"
echo [OK] 构建产物 / build output: %BUILT%
call :logwrite "构建产物: %BUILT%"
call :logwrite "产物大小: %BUILTSIZE% 字节"
call :logwrite "SHA-256 : %SHA256%"
exit /b 0

:build_failed
echo [X] 构建失败 / build failed. 日志末尾 / last lines:
powershell -NoProfile -ExecutionPolicy Bypass -File "%HELPER%" -Action tail -Path "%BLDLOG%" -Tail 30
call :logwrite "构建失败, 见 %BLDLOG%"
exit /b 1

:build_noprod
echo [X] 构建没有产出 / no build output: %BUILT%
call :logwrite "构建无产物"
exit /b 1

rem ============================================================
rem  缝合 / stitch
rem  把构建产物里的新类与资源盖到部署 jar 的解包结果上。
rem  Overlay the new classes and resources onto the unpacked deployed jar.
rem ============================================================
:do_stitch
echo === 缝合 / stitch ===
call :logwrite "---- 缝合 ----"
if not exist "%LIBJAR%" goto stitch_no_base
if exist "%STITCH%" rd /s /q "%STITCH%"
mkdir "%STITCH%\old"
mkdir "%STITCH%\new"
pushd "%STITCH%\old"
"%JAREXE%" xf "%LIBJAR%"
if errorlevel 1 goto stitch_unpack_old
popd
pushd "%STITCH%\new"
"%JAREXE%" xf "%BUILT%"
if errorlevel 1 goto stitch_unpack_new
popd

rem 已下线的功能, 旧包里还留着。xcopy 只覆盖不删除, 必须显式清。
rem Removed features survive in the old jar; xcopy never deletes, so purge.
set "O=%STITCH%\old\me\eldodebug\soar"
del /q "%O%\management\mods\impl\FogBlurMod.class" 2>nul
del /q "%O%\management\mods\impl\MicaGlassMod.class" 2>nul
del /q "%O%\management\mods\impl\ChinaHatMod.class" 2>nul
del /q "%O%\management\mods\impl\HaloMod.class" 2>nul
del /q "%O%\management\mods\impl\AuroraWingsMod.class" 2>nul
del /q "%O%\management\mods\impl\HandOutlineMod.class" 2>nul
rem 告示牌文字裁剪: OptiFine 已自带同样逻辑, 源码已删
del /q "%O%\injection\mixin\mixins\tileentity\MixinTileEntitySignRenderer.class" 2>nul
del /q "%O%\gui\mainmenu\impl\MicrosoftLoginScene*.class" 2>nul
del /q "%O%\management\account\microsoft\MicrosoftLoginWindow*.class" 2>nul
rem 内置浏览器: 缺 CEF 运行库, 功能整个删掉
del /q "%O%\mcef\*.class" 2>nul
rd /s /q "%O%\mcef" 2>nul
del /q "%O%\gui\GuiWebBrowser*.class" 2>nul
del /q "%O%\management\mods\impl\WebBrowserMod.class" 2>nul
del /q "%O%\management\download\file\*.*" 2>nul
rd /s /q "%O%\management\download\file" 2>nul
del /q "%STITCH%\old\assets\minecraft\shaders\post\fogblur.json" 2>nul
del /q "%STITCH%\old\assets\minecraft\shaders\post\mica.json" 2>nul
del /q "%STITCH%\old\assets\minecraft\shaders\program\fogblur.fsh" 2>nul
del /q "%STITCH%\old\assets\minecraft\shaders\program\fogblur.json" 2>nul
del /q "%STITCH%\old\assets\minecraft\shaders\program\mica.fsh" 2>nul
del /q "%STITCH%\old\assets\minecraft\shaders\program\mica.json" 2>nul
rem 源码里已无引用的资源
del /q "%STITCH%\old\assets\minecraft\soar\logo.png" 2>nul
del /q "%STITCH%\old\assets\minecraft\soar\mainmenu\microsoft-background.png" 2>nul
for %%i in (Blitz BuildBattle ClassicLobby CopsAndCrims Housing MegaWalls Pit Prototype Skyblock SmashHeroes Warlords) do del /q "%STITCH%\old\assets\minecraft\soar\icons\hypixel\%%i.png" 2>nul

rem 发行隔离: 旧包里这些不属于本项目。
rem Mechvibes 整个功能已删除 (音效包授权为个人使用, 不可再分发)。
del /q "%O%\management\mods\impl\MechvibesMod*.class" 2>nul
rd /s /q "%O%\management\mods\impl\mechibes" 2>nul
rd /s /q "%STITCH%\old\assets\minecraft\soar\mechvibes" 2>nul
rd /s /q "%STITCH%\new\me\eldodebug\soar\management\mods\impl\mechibes" 2>nul
del /q "%STITCH%\old\assets\minecraft\soar\hitfx\*.*" 2>nul
rd /s /q "%STITCH%\old\assets\minecraft\soar\hitfx" 2>nul
rem DangoMusic (me/sorihiko + assets/dangomusic + firebase.properties) 是本项目依赖的第三方模块, 必须保留。
rem DangoMusic is a real third-party module this build depends on; keep it.
del /q "%O%\gui\mainmenu\impl\TokenLoginScene*.class" 2>nul
rd /s /q "%O%\management\account\token" 2>nul
del /q "%O%\management\mods\impl\HitFXMod.class" 2>nul
del /q "%O%\management\event\impl\EventSelfSound.class" 2>nul

rem 源码目录已删但 build 里会留空目录, jar 会把空壳记进去
rd /s /q "%STITCH%\new\me\eldodebug\soar\mcef" 2>nul
rd /s /q "%STITCH%\new\me\eldodebug\soar\management\download\file" 2>nul
rd /s /q "%STITCH%\old\me\eldodebug\soar\mcef" 2>nul
rd /s /q "%STITCH%\old\me\eldodebug\soar\management\download\file" 2>nul

xcopy /y /e /q /i "%STITCH%\new\me\eldodebug" "%STITCH%\old\me\eldodebug" >nul
xcopy /y /e /q /i "%STITCH%\new\assets\minecraft" "%STITCH%\old\assets\minecraft" >nul
copy /y "%STITCH%\new\META-INF\MANIFEST.MF" "%STITCH%\old\META-INF\MANIFEST.MF" >nul
copy /y "%STITCH%\new\mixins.soar.json" "%STITCH%\old\mixins.soar.json" >nul
copy /y "%STITCH%\new\mixins.soar.refmap.json" "%STITCH%\old\mixins.soar.refmap.json" >nul

rem 根目录那份 LICENSE.txt 是内嵌 mixin 带来的 MIT 文本, 会盖住本项目的 LGPL 声明。
rem The root LICENSE.txt is an embedded MIT text that would shadow LGPL.
del /q "%STITCH%\old\LICENSE" 2>nul
del /q "%STITCH%\old\LICENSE.txt" 2>nul
del /q "%STITCH%\old\NOTICE" 2>nul
del /q "%STITCH%\old\NOTICE.txt" 2>nul
copy /y "%ROOT%\LICENSE" "%STITCH%\old\LICENSE" >nul
copy /y "%ROOT%\NOTICE.md" "%STITCH%\old\NOTICE.md" >nul
rd /s /q "%STITCH%\old\META-INF\licenses" 2>nul
xcopy /y /e /q /i "%STITCH%\new\META-INF\licenses" "%STITCH%\old\META-INF\licenses" >nul
copy /y "%STITCH%\new\META-INF\NOTICE.md" "%STITCH%\old\META-INF\NOTICE.md" >nul

pushd "%STITCH%\old"
del /q "%STITCH%\stitched.jar" 2>nul
"%JAREXE%" cfM "%STITCH%\stitched.jar" .
if errorlevel 1 goto stitch_pack_failed
popd
call :h_jar "%STITCH%\stitched.jar"
set "SHA1=%H_SHA1%"
if not defined SHA1 set "SHA1=unknown"
echo [OK] 缝合完成 / stitch done (sha1=%SHA1%)
call :logwrite "缝合产物 SHA-1: %SHA1%"
exit /b 0

:stitch_no_base
echo [X] 部署 jar 不存在, 无法缝合 / deployed jar missing: %LIBJAR%
echo     本脚本只更新已安装的客户端, 不做首次安装。
echo     This tool updates an installed client; it does not do first install.
call :logwrite "失败: 部署 jar 不存在"
exit /b 1

:stitch_unpack_old
popd
echo [X] 解包旧部署 jar 失败 / cannot unpack deployed jar
call :logwrite "失败: 解包旧部署 jar"
exit /b 1

:stitch_unpack_new
popd
echo [X] 解包构建产物失败 / cannot unpack build output
call :logwrite "失败: 解包构建产物"
exit /b 1

:stitch_pack_failed
popd
echo [X] 打包失败 / repack failed
call :logwrite "失败: 打包"
exit /b 1


rem ============================================================
rem  部署 / deploy
rem  问题④: 原先复制失败只提示"手工恢复", 没有自动回滚。
rem  现在: 备份 - 复制 - 复制后校验 - 任何一步失败立即恢复旧文件,
rem  旧文件原本不存在则删掉半成品, 并把结果写进日志。
rem  Old version told you to restore by hand. Now: backup, copy, validate,
rem  and on any failure restore the old jar (or delete the half-copied one).
rem ============================================================
:do_deploy
echo === 部署 / deploy ===
call :logwrite "---- 部署 ----"
set "ROLLBACK=NO"
set "HADOLD=NO"
set "BAKFILE="
if not exist "%LIBDIR%" mkdir "%LIBDIR%" >nul 2>nul
if not exist "%LIBDIR%" goto deploy_no_dir
if not exist "%STITCH%\stitched.jar" goto deploy_no_stitched

rem 时间戳用 powershell 取, 中文系统的 %DATE% 带「周二」前缀。
set "BKTS="
for /f "usebackq delims=" %%t in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmmss"`) do if not defined BKTS set "BKTS=%%t"
if not defined BKTS set "BKTS=backup"

if not exist "%LIBJAR%" goto deploy_no_old
set "HADOLD=YES"
call :h_hash "%LIBJAR%" sha256
set "OLDSHA256=%H_HASH%"
if not defined OLDSHA256 set "OLDSHA256=unknown"
set "BAKFILE=%LIBJAR%.bak-%BKTS%"
copy /y "%LIBJAR%" "%BAKFILE%" >nul
if errorlevel 1 goto deploy_backup_failed
if not exist "%BAKFILE%" goto deploy_backup_failed
call :h_hash "%BAKFILE%" sha256
if not "%H_HASH%"=="%OLDSHA256%" goto deploy_backup_broken
echo [OK] 已备份 / backed up: %BAKFILE%
call :logwrite "备份: %BAKFILE%"
goto deploy_copy

:deploy_no_old
echo [..] 没有旧 jar, 跳过备份 / no previous jar, backup skipped
call :logwrite "没有旧 jar, 跳过备份"

:deploy_copy
rem 目标文件可能被设成只读。先照常复制, 失败再去掉只读标记重试一次。
rem The target may be read-only: copy, and on failure clear the flag and retry once.
copy /y "%STITCH%\stitched.jar" "%LIBJAR%" >nul
if not errorlevel 1 goto deploy_copy_ok
attrib -R "%LIBJAR%" >nul 2>nul
copy /y "%STITCH%\stitched.jar" "%LIBJAR%" >nul
if errorlevel 1 goto deploy_copy_failed
:deploy_copy_ok
if not exist "%LIBJAR%" goto deploy_copy_missing
call :h_jar "%LIBJAR%"
if not "%H_STATUS%"=="OK" goto deploy_verify_bad
set "DEPLOYED_SIZE=%H_SIZE%"
set "SHA1=%H_SHA1%"
echo [OK] 已部署 / deployed: %LIBJAR%
echo     大小 / size   : %DEPLOYED_SIZE% 字节
echo     SHA-1         : %SHA1%
call :logwrite "部署目标: %LIBJAR%"
call :logwrite "部署大小: %DEPLOYED_SIZE% 字节"
call :logwrite "部署 SHA-1: %SHA1%"
call :logwrite "jar 条目: %H_ENTRIES%"
exit /b 0

rem ---- 失败分支, 全部走回滚 / all failures roll back ----
:deploy_no_dir
echo [X] 无法创建部署目录 / cannot create deploy folder: %LIBDIR%
call :logwrite "失败: 无法创建部署目录"
exit /b 1

:deploy_no_stitched
echo [X] 缝合产物不存在 / stitched jar missing: %STITCH%\stitched.jar
call :logwrite "失败: 缝合产物不存在"
exit /b 1

:deploy_backup_failed
echo [X] 备份失败, 未部署 / backup failed, nothing deployed. 目标: %LIBJAR%
call :logwrite "失败: 备份, 未部署"
exit /b 1

:deploy_backup_broken
echo [X] 备份文件校验不符, 未部署 / backup does not match the original.
echo     原文件没有被改动 / the original file is untouched.
call :logwrite "失败: 备份校验不符, 未部署"
exit /b 1

:deploy_copy_failed
echo [X] 复制失败 / copy failed: %LIBJAR%
call :logwrite "失败: 复制"
call :rollback
exit /b 1

:deploy_copy_missing
echo [X] 复制后目标不存在 / target missing after copy: %LIBJAR%
call :logwrite "失败: 复制后目标不存在"
call :rollback
exit /b 1

:deploy_verify_bad
echo [X] 部署后读不出这个 jar (状态 %H_STATUS%) / cannot read the deployed jar.
call :logwrite "失败: 部署后 jar 不可读, 状态 %H_STATUS%"
call :rollback
exit /b 1

rem ============================================================
rem  回滚 / rollback
rem  有旧 jar: 把备份盖回去并核对 SHA-256。
rem  原本没有 jar: 删掉这次复制出来的半成品。
rem  With a backup: copy it back and check its SHA-256.
rem  Without one: delete the half-written file this run created.
rem ============================================================
:rollback
if "%HADOLD%"=="NO" goto rb_delete_new
if not defined BAKFILE goto rb_no_backup
if not exist "%BAKFILE%" goto rb_no_backup
echo [..] 正在恢复旧 jar / restoring the previous jar ...
attrib -R "%LIBJAR%" >nul 2>nul
copy /y "%BAKFILE%" "%LIBJAR%" >nul
if errorlevel 1 goto rb_failed
call :h_hash "%LIBJAR%" sha256
if not "%H_HASH%"=="%OLDSHA256%" goto rb_mismatch
set "ROLLBACK=OK"
echo [OK] 已恢复旧 jar, 校验一致 / restored, checksum matches.
echo     备份保留 / backup kept: %BAKFILE%
call :logwrite "回滚: 成功, 已恢复旧 jar"
call :logwrite "回滚校验 SHA-256: %H_HASH%"
goto rb_done

:rb_delete_new
echo [..] 原本没有 jar, 删除这次写入的文件 / no previous jar, deleting this run output.
del /q "%LIBJAR%" 2>nul
if exist "%LIBJAR%" goto rb_del_failed
set "ROLLBACK=OK"
echo [OK] 已删除半成品 / half-written file removed.
call :logwrite "回滚: 成功, 已删除本次写入的文件 (原先不存在)"
goto rb_done

:rb_no_backup
echo [X] 找不到备份, 无法自动恢复 / no backup found, cannot auto-restore.
echo     请手工把 %LIBJAR%.bak-* 改回 %LIBJAR%。
set "ROLLBACK=FAILED"
call :logwrite "回滚: 失败, 找不到备份"
goto rb_done

:rb_failed
echo [X] 恢复失败 / restore copy failed. 备份在 / backup: %BAKFILE%
set "ROLLBACK=FAILED"
call :logwrite "回滚: 失败, 复制备份时出错"
goto rb_done

:rb_mismatch
echo [X] 恢复后校验仍不符 / checksum still wrong after restore.
echo     备份在 / backup: %BAKFILE%
set "ROLLBACK=FAILED"
call :logwrite "回滚: 失败, 恢复后校验不符"
goto rb_done

:rb_del_failed
echo [X] 删除失败, 文件仍被占用 / delete failed, file still locked: %LIBJAR%
set "ROLLBACK=FAILED"
call :logwrite "回滚: 失败, 删除本次文件时出错"
goto rb_done

:rb_done
goto :eof

rem ============================================================
rem  部署后校验 / post-deploy verify
rem ============================================================
:do_verify
echo === 校验 / verify ===
call :logwrite "---- 校验 ----"
set "VERIFYOK=1"
if not exist "%LIBJAR%" goto verify_no_jar
call :h_jar "%LIBJAR%"
if not "%H_STATUS%"=="OK" goto verify_unreadable
if not "%H_SIZE%"=="%DEPLOYED_SIZE%" goto verify_size_mismatch
echo [OK] 大小 / size   : %H_SIZE% 字节
echo [OK] 条目 / entries: %H_ENTRIES%
if not "%H_MIXINS%"=="1" goto verify_key_missing
if not "%H_REFMAP%"=="1" goto verify_key_missing
if not "%H_LICENSE%"=="1" goto verify_key_missing
echo [OK] 关键文件在位 / mixin config, refmap and licence present
call :logwrite "校验: 大小 %H_SIZE% 条目 %H_ENTRIES%"
goto verify_json

:verify_json
if not exist "%VJSON%" goto verify_done
if not defined SHA1 goto verify_done
findstr /c:"%SHA1%" "%VJSON%" >nul
if errorlevel 1 goto verify_json_stale
echo [OK] 版本清单 sha1 与 jar 一致 / manifest sha1 matches the jar
goto verify_done

:verify_json_stale
echo [warn] 版本清单里的 sha1 与 jar 不一致, 启动器会认为文件损坏。
echo [warn] manifest sha1 differs; the launcher will think the file is broken.
echo        下一步会尝试同步 / the next step will try to sync it.
call :logwrite "校验: 版本清单 sha1 暂时不一致 (等待同步)"
goto verify_done

:verify_no_jar
echo [X] 部署后找不到 jar / jar missing after deploy: %LIBJAR%
set "VERIFYOK=0"
goto verify_done

:verify_size_mismatch
echo [X] 大小不一致 / size mismatch: 期望 %DEPLOYED_SIZE%, 实际 %H_SIZE%
set "VERIFYOK=0"
goto verify_done

:verify_unreadable
echo [X] jar 无法读取 / jar unreadable (status %H_STATUS%)
set "VERIFYOK=0"
goto verify_done

:verify_key_missing
echo [X] jar 里缺少关键文件 / missing mixin config, refmap or licence
echo     MIXINS=%H_MIXINS% REFMAP=%H_REFMAP% LICENSE=%H_LICENSE%
set "VERIFYOK=0"

:verify_done
if "%VERIFYOK%"=="1" goto verify_pass
echo --- 校验未通过 / verify failed ---
call :logwrite "校验: 未通过"
exit /b 1

:verify_pass
echo --- 校验通过 / verify passed ---
call :logwrite "校验: 通过"
exit /b 0


rem ============================================================
rem  同步版本清单 / sync version manifest
rem  问题⑥: 原先用行数组正则替换 "size" / "sha1",
rem  位置靠猜, 一旦格式变化就改错行。现在交给 helper:
rem  ConvertFrom-Json 精确定位 soar:* 条目, 写前备份,
rem  写后重新解析验证, 任何不符立刻恢复备份。
rem  Old version regex-replaced lines by position. The helper parses the JSON,
rem  targets the soar:* entry, backs up, writes, re-parses, and restores on
rem  any mismatch.
rem ============================================================
:do_sync_manifest
if not exist "%VJSON%" goto manifest_missing
if not exist "%LIBJAR%" goto manifest_nojar
echo === 同步版本清单 / sync manifest ===
call :h_manifest_sync "%VJSON%" "%LIBJAR%"
if "%H_STATUS%"=="OK" goto manifest_ok
if "%H_STATUS%"=="UNCHANGED" goto manifest_same
if "%H_STATUS%"=="NOMATCH" goto manifest_nomatch
if "%H_STATUS%"=="VALIDATEFAIL" goto manifest_validate_fail
goto manifest_generic_fail

:manifest_ok
echo [OK] 版本清单已同步 / manifest synced
echo     size=%H_SIZE%  sha1=%H_SHA1%
echo     备份 / backup: %H_BACKUP%
call :logwrite "版本清单已同步: size=%H_SIZE% sha1=%H_SHA1%"
call :logwrite "版本清单备份: %H_BACKUP%"
exit /b 0

:manifest_same
echo [OK] 版本清单已是新值 / manifest already matches
call :logwrite "版本清单无需修改"
exit /b 0

:manifest_missing
echo [warn] 版本清单不存在, 跳过同步 / no manifest, sync skipped: %VJSON%
call :logwrite "警告: 版本清单不存在, 跳过同步"
exit /b 0

:manifest_nojar
echo [warn] 部署 jar 不存在, 跳过清单同步 / no deployed jar, sync skipped
call :logwrite "警告: 部署 jar 不存在, 跳过清单同步"
exit /b 0

:manifest_nomatch
echo [X] 版本清单里没有该条目 / entry not found: soar:%SOAR_LIB_NAME%:%SOAR_LIB_VERSION%
echo     需要手工添加, 或者检查菜单 6 里的库名与库版本。
echo     Add it by hand, or check the library name and version in menu 6.
call :logwrite "失败: 版本清单无对应条目, 未修改"
set "VERIFYOK=0"
exit /b 0

:manifest_validate_fail
echo [X] 写入后校验失败, 已恢复原清单 / validate failed, original restored.
echo     原因 / reason : %H_DETAIL%
echo     恢复成功 / restored: %H_RESTORED%
echo     备份 / backup : %H_BACKUP%
call :logwrite "失败: 清单写入校验失败 (%H_DETAIL%), 已恢复=%H_RESTORED%"
exit /b 1

:manifest_generic_fail
echo [X] 清单同步失败 / manifest sync failed, 状态 / status: %H_STATUS%
if defined H_DETAIL echo     详情 / detail: %H_DETAIL%
if defined H_BACKUP echo     备份 / backup: %H_BACKUP%
call :logwrite "失败: 清单同步 %H_STATUS% %H_DETAIL%"
exit /b 1

rem ============================================================
rem  同步分发包 / sync release package
rem  问题①: 原先写的是 if not exist "%PKGJAR%" goto pkg_copy,
rem  分发包里正好没有这个 jar 时反而跳过复制 —— 逻辑整个反了。
rem  现在的顺序: 查源 - 建目录 - 无条件复制 - 查返回值 - 复验存在
rem  - 比对大小与 SHA-256。任何一步不过都明确报错。
rem  The old guard skipped the copy exactly when the jar was missing. New order:
rem  check source, create folder, always copy, check return, verify presence,
rem  then compare size and SHA-256.
rem ============================================================
:do_sync_package
if not defined SOAR_PKG goto pkg_skip
if not exist "%SOAR_PKG%" goto pkg_missing
echo === 同步分发包 / sync release package ===
call :logwrite "---- 同步分发包 ----"
if not exist "%LIBJAR%" goto pkg_no_source

rem 源文件的大小与 SHA-256 作为比对基准 / baseline from the deployed jar
call :h_hash "%LIBJAR%" sha256
set "SRCSHA256=%H_HASH%"
for %%f in ("%LIBJAR%") do set "SRCSIZE=%%~zf"

rem 目标目录按需创建, 不管 jar 在不在 / create the folder regardless
if not exist "%SOAR_PKG%\libraries" mkdir "%SOAR_PKG%\libraries" >nul 2>nul
if not exist "%SOAR_PKG%\libraries\soar" mkdir "%SOAR_PKG%\libraries\soar" >nul 2>nul
if not exist "%SOAR_PKG%\libraries\soar\%SOAR_LIB_NAME%" mkdir "%SOAR_PKG%\libraries\soar\%SOAR_LIB_NAME%" >nul 2>nul
if not exist "%PKGDIR%" mkdir "%PKGDIR%" >nul 2>nul
if not exist "%PKGDIR%" goto pkg_no_dir

rem 无条件复制 / copy unconditionally
copy /y "%LIBJAR%" "%PKGJAR%" >nul
if errorlevel 1 goto pkg_copy_fail
if not exist "%PKGJAR%" goto pkg_copy_missing

rem 复制后再验一次, 不看返回值只看事实 / verify the result, not the return code
call :h_jar "%PKGJAR%"
if not "%H_STATUS%"=="OK" goto pkg_bad_jar
if not "%H_SIZE%"=="%SRCSIZE%" goto pkg_size_mismatch
call :h_hash "%PKGJAR%" sha256
if not "%H_HASH%"=="%SRCSHA256%" goto pkg_hash_mismatch
echo [OK] 分发包 jar 已更新 / package jar updated
echo     大小 / size : %H_SIZE% 字节
echo     SHA-256     : %H_HASH%
call :logwrite "分发包 jar: 已更新, 大小 %H_SIZE%, SHA-256 %H_HASH%"

rem 清单与 install.bat 用分发包自己的 jar 算 / sync from the package jar itself
call :h_hash "%PKGJAR%" sha1
set "PKGSHA1=%H_HASH%"

if not exist "%PKGJSON%" goto pkg_bat
call :h_manifest_sync "%PKGJSON%" "%PKGJAR%"
if "%H_STATUS%"=="OK" echo [OK] 分发包版本清单已同步 / package manifest synced
if "%H_STATUS%"=="OK" call :logwrite "分发包清单已同步: %H_SIZE% %H_SHA1%"
if "%H_STATUS%"=="UNCHANGED" echo [OK] 分发包版本清单已是新值 / package manifest already matches
if "%H_STATUS%"=="NOMATCH" echo [warn] 分发包清单里没有该条目 / package manifest lacks the entry
if "%H_STATUS%"=="NOMATCH" call :logwrite "警告: 分发包清单无对应条目"
if "%H_STATUS%"=="VALIDATEFAIL" echo [warn] 分发包清单校验失败已恢复 / package manifest restored after validate failure
if "%H_STATUS%"=="VALIDATEFAIL" call :logwrite "警告: 分发包清单校验失败, 已恢复"

:pkg_bat
if not exist "%PKGBAT%" goto pkg_done
set "SHA1=%PKGSHA1%"
call :h_installer_sync "%PKGBAT%"
if "%H_STATUS%"=="OK" echo [OK] 分发包 install.bat 校验值已同步 / installer checksum synced
if "%H_STATUS%"=="OK" call :logwrite "分发包 install.bat 已同步: %PKGSHA1%"
if "%H_STATUS%"=="UNCHANGED" echo [OK] 分发包 install.bat 已是新值 / installer already matches
if "%H_STATUS%"=="NOCONST" echo [warn] install.bat 里没有 40 位校验常量 / no 40-hex constant found
if "%H_STATUS%"=="NOCONST" call :logwrite "警告: install.bat 无校验常量, 跳过"
if "%H_STATUS%"=="REVERTED" echo [warn] install.bat 写入校验失败已恢复 / installer restored
if "%H_STATUS%"=="REVERTED" call :logwrite "警告: install.bat 写入校验失败, 已恢复"

:pkg_done
echo 分发包已更新 / release package updated
call :logwrite "分发包已更新"
exit /b 0

:pkg_skip
call :logwrite "未配置分发包, 跳过"
exit /b 0

:pkg_missing
echo [warn] 分发包目录不存在, 跳过 / package folder missing, skipped: %SOAR_PKG%
call :logwrite "分发包目录不存在, 跳过"
exit /b 0

:pkg_no_source
echo [X] 部署 jar 不存在, 无法同步分发包 / no deployed jar, cannot sync package
call :logwrite "失败: 部署 jar 不存在, 未同步分发包"
exit /b 1

:pkg_no_dir
echo [X] 无法创建分发包目录 / cannot create package folder: %PKGDIR%
call :logwrite "失败: 无法创建分发包目录"
exit /b 1

:pkg_copy_fail
echo [X] 复制到分发包失败 / copy into package failed: %PKGJAR%
echo     可能被资源管理器或打包程序占用 / maybe opened by Explorer or a packer
call :logwrite "失败: 复制到分发包"
exit /b 1

:pkg_copy_missing
echo [X] 复制后分发包里没有这个 jar / jar absent in package after copy: %PKGJAR%
call :logwrite "失败: 复制后分发包缺 jar"
exit /b 1

:pkg_bad_jar
echo [X] 分发包里的 jar 不可读 / package jar unreadable, 状态 / status: %H_STATUS%
call :logwrite "失败: 分发包 jar 不可读 %H_STATUS%"
exit /b 1

:pkg_size_mismatch
echo [X] 分发包 jar 大小不符 / package jar size mismatch
echo     期望 / expected: %SRCSIZE%  实际 / actual: %H_SIZE%
call :logwrite "失败: 分发包 jar 大小不符 %SRCSIZE% vs %H_SIZE%"
exit /b 1

:pkg_hash_mismatch
echo [X] 分发包 jar 校验不符 / package jar checksum mismatch
echo     期望 / expected: %SRCSHA256%
echo     实际 / actual  : %H_HASH%
call :logwrite "失败: 分发包 jar 校验不符"
exit /b 1


rem ============================================================
rem  OptiFine 提示 / OptiFine hint
rem  公开分发包按 OptiFine 自身许可不含它, 所以这里只提示, 绝不改清单。
rem  The public package excludes OptiFine by its licence, so this
rem  only warns; it never edits the manifest.
rem ============================================================
:optifine_hint
if not exist "%VJSON%" goto :eof
findstr /i /c:"optifine" "%VJSON%" >nul 2>nul
if not errorlevel 1 goto of_hint_yes
echo [warn] 版本清单里没有 OptiFine / no OptiFine entry in the manifest.
echo        公开分发包按许可不含高清修复, 这是正常的。
echo        本机想开光影或补帧, 把 optifine-1.8.9.jar 与清单条目自行加回。
call :logwrite "提示: 版本清单缺少 OptiFine 条目 (公开包按许可不含, 属正常)"
goto :eof
:of_hint_yes
echo [OK] 版本清单含 OptiFine 条目 / OptiFine present in the manifest (local only).
goto :eof

rem ============================================================
rem  收尾 / summary
rem ============================================================
:summary
echo.
echo ============================================================
echo   完成 / done
echo ============================================================
echo   部署 jar / deployed  : %LIBJAR%
echo   大小 / size          : %DEPLOYED_SIZE% 字节
echo   SHA-1                : %SHA1%
echo   SHA-256 (构建产物)   : %SHA256%
echo   分发包 / package     : %SOAR_PKG%
echo   日志 / log           : %LOG%
echo ------------------------------------------------------------
call :logwrite "==== 完成 ===="
call :logwrite "部署 jar: %LIBJAR%"
call :logwrite "大小: %DEPLOYED_SIZE% 字节"
call :logwrite "SHA-1: %SHA1%"
goto :eof

rem ============================================================
rem  失败分支 / failure branches
rem  每个分支都把自己的状态写进日志, 方便菜单 7 回看。
rem  Every branch records its state so menu 7 shows what happened.
rem ============================================================
:fail_env
echo.
echo [X] 已中止: 环境检测未通过 / aborted: environment check failed
echo     什么都没改动 / nothing was changed.
call :logwrite "==== 中止: 环境检测未通过 ===="
goto fail_end

:fail_game
echo.
echo [X] 已中止: 游戏还在运行 / aborted: the game is still running
echo     退出游戏后重试 / close the game and try again.
call :logwrite "==== 中止: 游戏仍在运行 ===="
goto fail_end

:fail_build
echo.
echo [X] 已中止: 构建失败 / aborted: build failed
echo     构建日志 / build log: %BLDLOG%
echo     什么都没部署 / nothing was deployed.
call :logwrite "==== 中止: 构建失败 ===="
goto fail_end

:fail_stitch
echo.
echo [X] 已中止: 缝合失败 / aborted: stitch failed
echo     部署 jar 没有被改动 / the deployed jar was not changed.
call :logwrite "==== 中止: 缝合失败 ===="
goto fail_end

:fail_deploy
echo.
echo [X] 已中止: 部署失败 / aborted: deploy failed
if "%ROLLBACK%"=="OK" echo [OK] 旧 jar 已自动恢复 / the previous jar was restored automatically.
if "%ROLLBACK%"=="FAILED" echo [X] 自动恢复也失败了, 请手工处理备份文件。
if "%ROLLBACK%"=="FAILED" echo [X] Automatic restore also failed; recover the backup by hand.
if not defined ROLLBACK echo     没有需要恢复的文件 / nothing needed restoring.
call :logwrite "==== 中止: 部署失败, 回滚=%ROLLBACK% ===="
goto fail_end

:fail_verify
echo.
echo [X] 已中止: 部署后校验未通过 / aborted: post-deploy verify failed
echo     部署文件可能不完整, 确认游戏能启动 / the deployed file may be incomplete.
call :logwrite "==== 中止: 校验未通过 ===="
goto fail_end

:fail_end
echo.
echo 日志 / log: %LOG%
if defined SOAR_BUILD_ACTION goto end
set "ANY="
set /p "ANY=按回车返回菜单 / enter to continue: "
goto menu

rem ============================================================
rem  缺少 helper / helper missing
rem ============================================================
:no_helper
echo [X] 缺少 tools\soar-helper.ps1 / helper script missing:
echo     %HELPER%
echo     哈希、JSON 读写、进程识别都由它完成, 没有它无法继续。
echo     It handles hashing, JSON editing and process checks; without it
echo     the build tool cannot run.
echo     从 Git 重新取回这个文件 / restore it from Git:
echo     git checkout -- tools/soar-helper.ps1
set "FAILRC=1"
goto end

rem ============================================================
rem  配置文件缺失 / config missing
rem ============================================================
:no_cfg
echo [X] 无法创建 build-config.ini / cannot create the config file.
echo     当前目录是否可写? / is the current folder writable?
echo     %CFG%
set "FAILRC=1"
goto end

rem ============================================================
rem  退出 / exit
rem ============================================================
:end
rem 无人值守时不留窗口; 手动运行时等一下让人看到结果。
rem Unattended runs must not wait; manual runs should show the result.
if defined SOAR_BUILD_ACTION goto real_end
echo.
if "%SEL%"=="0" echo 再见 / bye.
if not "%SEL%"=="0" timeout /t 4 /nobreak >nul 2>nul

:real_end
endlocal
if defined FAILRC exit /b 1
exit /b 0
