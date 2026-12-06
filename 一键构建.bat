@echo off
rem ============================================================
rem  SoarClient-Custom 构建工具
rem
rem  流程：源码构建 -> 产物缝合 -> 部署到 Minecraft -> 同步版本清单
rem
rem  所有路径来自 build-config.ini（首次运行生成，不进 Git）。
rem  也可以用同名环境变量覆盖：SOAR_JDK8 / SOAR_MC_DIR / SOAR_VERSION
rem  / SOAR_LIB_NAME / SOAR_LIB_VERSION / SOAR_PKG。
rem
rem  无人值守：设置 SOAR_BUILD_ACTION=<菜单编号> 直接执行后退出。
rem ============================================================
setlocal enabledelayedexpansion
cd /d "%~dp0"

set "ROOT=%~dp0"
if "%ROOT:~-1%"=="\" set "ROOT=%ROOT:~0,-1%"
set "CFG=%ROOT%\build-config.ini"
set "LOGDIR=%ROOT%\logs"
set "STITCH=%ROOT%\_stitch"
set "BUILT=%ROOT%\build\libs\SoarClient-Release.jar"
set "BLDLOG=%ROOT%\build\build.log"
set "GAMEDIR="
set "VJSON="
set "VJAR="
set "LIBJAR="
set "PKGJAR="
set "PKGJSON="
set "PKGBAT="
set "TS="
set "LOG="
set "SEL="
set "GITSHA="

rem env vars override build-config.ini: stash them first，then re-apply after loading ini
set "_ENV_JDK8=%SOAR_JDK8%"
set "_ENV_MC_DIR=%SOAR_MC_DIR%"
set "_ENV_VERSION=%SOAR_VERSION%"
set "_ENV_LIB_NAME=%SOAR_LIB_NAME%"
set "_ENV_LIB_VERSION=%SOAR_LIB_VERSION%"
set "_ENV_PKG=%SOAR_PKG%"

if not exist "%LOGDIR%" mkdir "%LOGDIR%"

if not exist "%CFG%" (
    call :first_run
    if errorlevel 1 goto end
)

call :load_config
call :derive_paths

if defined SOAR_BUILD_ACTION (
    set "SEL=%SOAR_BUILD_ACTION%"
    goto dispatch
)

:menu
cls
echo ============================================================
echo   SoarClient-Custom 构建工具
echo ============================================================
echo   JDK 8      : %SOAR_JDK8%
echo   Minecraft  : %SOAR_MC_DIR%
echo   版本名     : %SOAR_VERSION%
echo   库坐标     : soar:%SOAR_LIB_NAME%:%SOAR_LIB_VERSION%
echo   分发包     : %SOAR_PKG%
echo ------------------------------------------------------------
echo   1. 完整构建并部署（构建 - 缝合 - 部署 - 同步清单）
echo   2. 仅构建 JAR（不部署）
echo   3. 仅部署已有构建产物（跳过 Gradle）
echo   4. 清理构建缓存
echo   5. 检查构建环境
echo   6. 修改构建配置
echo   7. 查看最近一次构建日志
echo   0. 退出
echo ------------------------------------------------------------
set "SEL="
set /p "SEL=请输入编号后回车: "
if not defined SEL (
    if defined SOAR_BUILD_ACTION goto end
    goto menu
)

:dispatch
if "%SEL%"=="1" goto action_full
if "%SEL%"=="2" goto action_build_only
if "%SEL%"=="3" goto action_deploy_only
if "%SEL%"=="4" goto action_clean
if "%SEL%"=="5" goto action_env
if "%SEL%"=="6" goto action_config
if "%SEL%"=="7" goto action_lastlog
if "%SEL%"=="0" goto end
echo [warn] 没有这个编号: %SEL%
goto menu

rem ============================================================
rem  1) 完整构建并部署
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
call :do_sync_package
call :summary
goto after_action

rem ============================================================
rem  2) 仅构建 JAR
rem ============================================================
:action_build_only
call :new_log build
call :check_env
if errorlevel 1 goto fail_env
call :check_game_running
if errorlevel 1 goto fail_game
call :do_build
if errorlevel 1 goto fail_build
call :compute_sha256 "%BUILT%"
call :logwrite "产物      : %BUILT%"
call :logwrite "SHA-256   : %SHA256%"
call :logwrite "结果      : 成功"
echo.
echo 构建成功
echo 产物    : %BUILT%
echo SHA-256 : %SHA256%
goto after_action

rem ============================================================
rem  3) 仅部署已有构建产物
rem ============================================================
:action_deploy_only
call :new_log deploy
call :check_env
if errorlevel 1 goto fail_env
call :check_game_running
if errorlevel 1 goto fail_game
if not exist "%BUILT%" (
    echo [X] 没有构建产物: %BUILT%
    echo     请先执行「仅构建 JAR」。
    call :logwrite "结果      : 失败（没有构建产物）"
    goto after_action
)
call :do_ensure_version
if errorlevel 1 goto fail_deploy
call :do_stitch
if errorlevel 1 goto fail_stitch
call :do_deploy
if errorlevel 1 goto fail_deploy
call :do_verify
if errorlevel 1 goto fail_verify
call :do_sync_package
call :summary
goto after_action

rem ============================================================
rem  4) 清理构建缓存
rem ============================================================
:action_clean
echo 将删除以下目录：
echo   %ROOT%\build
echo   %STITCH%
echo   %ROOT%\.gradle
echo 注意：.gradle 删掉后下次构建要重新解压依赖，会明显变慢。
set "YN="
set /p "YN=确认清理？(y/N): "
if /i not "%YN%"=="y" goto menu
if exist "%ROOT%\build" rd /s /q "%ROOT%\build"
if exist "%STITCH%" rd /s /q "%STITCH%"
if exist "%ROOT%\.gradle" rd /s /q "%ROOT%\.gradle"
echo 已清理。
goto after_action

rem ============================================================
rem  5) 检查构建环境
rem ============================================================
:action_env
call :check_env
echo.
if defined SOAR_BUILD_ACTION goto end
set "ANY="
set /p "ANY=按回车返回菜单... "
goto menu

rem ============================================================
rem  6) 修改构建配置
rem ============================================================
:action_config
call :prompt_config
call :save_config
call :load_config
call :derive_paths
echo 已保存: %CFG%
echo.
if defined SOAR_BUILD_ACTION goto end
set "ANY="
set /p "ANY=按回车返回菜单... "
goto menu

rem ============================================================
rem  7) 查看最近一次构建日志
rem ============================================================
:action_lastlog
set "LASTLOG="
for /f "delims=" %%f in ('dir /b /o-d "%LOGDIR%\*.log" 2^>nul') do if not defined LASTLOG set "LASTLOG=%LOGDIR%\%%f"
if not defined LASTLOG (
    echo [warn] 还没有构建日志。
) else (
    echo 日志: !LASTLOG!
    echo ------------------------------------------------------------
    powershell -NoProfile -Command "Get-Content -LiteralPath '!LASTLOG!' -Tail 60"
    echo ------------------------------------------------------------
)
if defined SOAR_BUILD_ACTION goto end
set "ANY="
set /p "ANY=按回车返回菜单... "
goto menu

:after_action
if defined SOAR_BUILD_ACTION goto end
echo.
set "ANY="
set /p "ANY=按回车返回菜单... "
goto menu

rem ============================================================
rem  配置读写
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
rem re-apply env overrides
if defined _ENV_JDK8 set "SOAR_JDK8=%_ENV_JDK8%"
if defined _ENV_MC_DIR set "SOAR_MC_DIR=%_ENV_MC_DIR%"
if defined _ENV_VERSION set "SOAR_VERSION=%_ENV_VERSION%"
if defined _ENV_LIB_NAME set "SOAR_LIB_NAME=%_ENV_LIB_NAME%"
if defined _ENV_LIB_VERSION set "SOAR_LIB_VERSION=%_ENV_LIB_VERSION%"
if defined _ENV_PKG set "SOAR_PKG=%_ENV_PKG%"
goto :eof

:save_config
> "%CFG%" echo # SoarClient-Custom 构建配置
>> "%CFG%" echo # 只对这台机器有效，不要提交到 Git。
>> "%CFG%" echo # 值留空表示不启用对应步骤。
>> "%CFG%" echo.
>> "%CFG%" echo # JDK 8 根目录，必须含 bin\javac.exe
>> "%CFG%" echo SOAR_JDK8=%SOAR_JDK8%
>> "%CFG%" echo.
>> "%CFG%" echo # Minecraft 目录，即含 versions 与 libraries 的那一层
>> "%CFG%" echo SOAR_MC_DIR=%SOAR_MC_DIR%
>> "%CFG%" echo.
>> "%CFG%" echo # versions 下的版本名，同时也是版本 json 的文件名
>> "%CFG%" echo SOAR_VERSION=%SOAR_VERSION%
>> "%CFG%" echo.
>> "%CFG%" echo # 客户端 jar 在 libraries 里的坐标，见版本 json 的 soar:* 条目
>> "%CFG%" echo SOAR_LIB_NAME=%SOAR_LIB_NAME%
>> "%CFG%" echo SOAR_LIB_VERSION=%SOAR_LIB_VERSION%
>> "%CFG%" echo.
>> "%CFG%" echo # 分发包目录，可选，留空跳过同步
>> "%CFG%" echo SOAR_PKG=%SOAR_PKG%
goto :eof

:prompt_config
echo 直接回车表示保留当前值。
echo.
set "TMPV="
set /p "TMPV=JDK 8 根目录 [%SOAR_JDK8%]: "
if defined TMPV set "SOAR_JDK8=%TMPV%"
set "TMPV="
set /p "TMPV=Minecraft 目录 [%SOAR_MC_DIR%]: "
if defined TMPV set "SOAR_MC_DIR=%TMPV%"
set "TMPV="
set /p "TMPV=版本名 [%SOAR_VERSION%]: "
if defined TMPV set "SOAR_VERSION=%TMPV%"
set "TMPV="
set /p "TMPV=客户端库名 [%SOAR_LIB_NAME%]: "
if defined TMPV set "SOAR_LIB_NAME=%TMPV%"
set "TMPV="
set /p "TMPV=客户端库版本 [%SOAR_LIB_VERSION%]: "
if defined TMPV set "SOAR_LIB_VERSION=%TMPV%"
set "TMPV="
set /p "TMPV=分发包目录，可留空 [%SOAR_PKG%]: "
if defined TMPV set "SOAR_PKG=%TMPV%"
goto :eof

rem ============================================================
rem  首次运行：没有 build-config.ini
rem ============================================================
:first_run
echo ============================================================
echo   首次运行，还没有 build-config.ini
echo ============================================================
echo.
if defined SOAR_BUILD_ACTION goto first_run_silent

call :detect_jdk
call :detect_mcdir
if not defined SOAR_VERSION set "SOAR_VERSION=1.8.9-SoarClient"
if not defined SOAR_LIB_NAME set "SOAR_LIB_NAME=soarclient"
if not defined SOAR_LIB_VERSION set "SOAR_LIB_VERSION=7.1.2"
call :prompt_config
call :save_config
echo.
echo 已生成: %CFG%
echo 下次可直接编辑这个文件，或再次运行选 6 修改。
echo.
goto :eof

:first_run_silent
call :detect_jdk
call :detect_mcdir
if not defined SOAR_VERSION set "SOAR_VERSION=1.8.9-SoarClient"
if not defined SOAR_LIB_NAME set "SOAR_LIB_NAME=soarclient"
if not defined SOAR_LIB_VERSION set "SOAR_LIB_VERSION=7.1.2"
call :save_config
goto :eof

rem 只在系统常见安装位置探测 JDK 8，不写死任何盘符。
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
rem  路径推导
rem ============================================================
:derive_paths
set "JAVA_HOME=%SOAR_JDK8%"
set "JAREXE=%SOAR_JDK8%\bin\jar.exe"
set "JAVACEXE=%SOAR_JDK8%\bin\javac.exe"
set "JAVAEXE=%SOAR_JDK8%\bin\java.exe"
set "GAMEDIR="
set "VJSON="
set "VJAR="
set "LIBJAR="
set "PKGJAR="
set "PKGJSON="
set "PKGBAT="
if defined SOAR_MC_DIR (
    set "GAMEDIR=%SOAR_MC_DIR%\versions\%SOAR_VERSION%"
    set "VJSON=!GAMEDIR!\%SOAR_VERSION%.json"
    set "VJAR=!GAMEDIR!\%SOAR_VERSION%.jar"
    set "LIBDIR=%SOAR_MC_DIR%\libraries\soar\%SOAR_LIB_NAME%\%SOAR_LIB_VERSION%"
    set "LIBJAR=!LIBDIR!\%SOAR_LIB_NAME%-%SOAR_LIB_VERSION%.jar"
)
if defined SOAR_PKG (
    set "PKGJAR=%SOAR_PKG%\libraries\soar\%SOAR_LIB_NAME%\%SOAR_LIB_VERSION%\%SOAR_LIB_NAME%-%SOAR_LIB_VERSION%.jar"
    set "PKGJSON=%SOAR_PKG%\versions\%SOAR_VERSION%\%SOAR_VERSION%.json"
    set "PKGBAT=%SOAR_PKG%\install.bat"
)
goto :eof

rem ============================================================
rem  日志
rem ============================================================
:new_log
for /f "usebackq delims=" %%t in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmmss"`) do set "TS=%%t"
if not defined TS set "TS=unknown"
set "LOG=%LOGDIR%\build-%TS%.log"
set "GITSHA=unknown"
for /f "delims=" %%g in ('git rev-parse --short HEAD 2^>nul') do if "%GITSHA%"=="unknown" set "GITSHA=%%g"
> "%LOG%" echo ==== SoarClient-Custom 构建日志 ====
>> "%LOG%" echo 开始时间  : %TS%
>> "%LOG%" echo 动作      : %~1
>> "%LOG%" echo Git 提交  : %GITSHA%
>> "%LOG%" echo 工作目录  : %ROOT%
>> "%LOG%" echo 配置文件  : %CFG%
>> "%LOG%" echo JDK 8     : %SOAR_JDK8%
>> "%LOG%" echo Minecraft : %SOAR_MC_DIR%
>> "%LOG%" echo 版本名    : %SOAR_VERSION%
>> "%LOG%" echo 部署目标  : %LIBJAR%
>> "%LOG%" echo.
if exist "%JAVAEXE%" (
    for /f "usebackq delims=" %%v in (`"%JAVAEXE%" -version 2^>^&1`) do >> "%LOG%" echo(%%v
)
>> "%LOG%" echo.
echo 日志: %LOG%
goto :eof

:logwrite
if defined LOG >> "%LOG%" echo %~1
goto :eof

rem ============================================================
rem  环境检测
rem ============================================================
:check_env
set "ENVOK=1"
echo --- 环境检测 ---

if not defined SOAR_JDK8 goto env_no_jdk
if not exist "%JAVACEXE%" goto env_bad_jdk
set "JVMAJOR="
"%JAVAEXE%" -version 2> "%TEMP%\soar-javaver.txt"
for /f "tokens=3" %%v in ('findstr /i "version" "%TEMP%\soar-javaver.txt"') do if not defined JVMAJOR set "JVMAJOR=%%~v"
del /q "%TEMP%\soar-javaver.txt" >nul 2>nul
if not defined JVMAJOR goto env_bad_java
echo %JVMAJOR% | findstr /b /c:"1.8" >nul
if errorlevel 1 goto env_wrong_java
echo [OK] JDK 8: %SOAR_JDK8% (java %JVMAJOR%)
goto env_gradle

:env_no_jdk
echo [X] 没有配置 JDK 8 路径。
echo     菜单 6 里填入 JDK 8 根目录，例如 C:\Program Files\Eclipse Adoptium\jdk8u402-b06
set "ENVOK=0"
goto env_gradle

:env_bad_jdk
echo [X] JDK 8 路径不对，找不到: %JAVACEXE%
set "ENVOK=0"
goto env_gradle

:env_bad_java
echo [X] 无法执行 %JAVAEXE% -version
set "ENVOK=0"
goto env_gradle

:env_wrong_java
echo [X] 需要 JDK 8，当前是 %JVMAJOR%。Gradle 4.7 在更高版本上起不来。
set "ENVOK=0"

:env_gradle
if not exist "%ROOT%\gradlew.bat" goto env_no_gradle
echo [OK] Gradle wrapper: %ROOT%\gradlew.bat
goto env_libs

:env_no_gradle
echo [X] 缺少 gradlew.bat，确认当前目录是项目根目录。
set "ENVOK=0"

:env_libs
if not exist "%ROOT%\libs" goto env_no_libs
set "LIBCNT=0"
for %%f in ("%ROOT%\libs\*.jar") do set /a LIBCNT+=1
if "%LIBCNT%"=="0" goto env_empty_libs
echo [OK] libs\ 下 %LIBCNT% 个 jar
goto env_mc

:env_no_libs
echo [X] 缺少 libs\ 目录，build.gradle 依赖这里的 jar。
set "ENVOK=0"
goto env_mc

:env_empty_libs
echo [X] libs\ 里没有 jar，构建会失败。
set "ENVOK=0"

:env_mc
if not defined SOAR_MC_DIR goto env_no_mc
if not exist "%SOAR_MC_DIR%" goto env_bad_mc
echo [OK] Minecraft: %SOAR_MC_DIR%
goto env_version

:env_no_mc
echo [X] 没有配置 Minecraft 目录。
echo     菜单 6 里填入含 versions 与 libraries 的那一层。
set "ENVOK=0"
goto env_summary

:env_bad_mc
echo [X] Minecraft 目录不存在: %SOAR_MC_DIR%
set "ENVOK=0"
goto env_summary

:env_version
if not exist "%GAMEDIR%" (
    echo [warn] 版本目录不存在，部署时会创建: %GAMEDIR%
    goto env_libdir
)
if not exist "%VJSON%" (
    echo [warn] 版本目录在，但清单缺失: %VJSON%
    echo     部署时会尝试从分发包补一份。
    goto env_libdir
)
echo [OK] 版本清单: %VJSON%
set "WPROBE=%GAMEDIR%\.soar-write-test"
> "%WPROBE%" echo probe 2>nul
if not exist "%WPROBE%" goto env_readonly
del /q "%WPROBE%" >nul 2>nul
echo [OK] 版本目录可写

:env_libdir
if defined LIBDIR if not exist "%LIBDIR%" echo [warn] 部署目录不存在，会自动创建: %LIBDIR%
if defined LIBDIR if exist "%LIBDIR%" echo [OK] 部署目录: %LIBDIR%
goto env_summary

:env_readonly
echo [X] 版本目录不可写: %GAMEDIR%
echo     检查是否只读、是否被启动器占用。
set "ENVOK=0"

:env_summary
if "%ENVOK%"=="1" goto env_pass
echo --- 环境检测未通过，先修上面的问题 ---
if defined LOG call :logwrite "环境检测: 未通过"
exit /b 1

:env_pass
echo --- 环境检测通过 ---
if defined LOG call :logwrite "环境检测: 通过"
exit /b 0

rem 只查 javaw.exe。gradle 守护进程同样是 java.exe，查 java.exe 会把构建自己当成游戏。
:check_game_running
powershell -NoProfile -Command "if (Get-Process javaw -ErrorAction SilentlyContinue) { exit 1 } else { exit 0 }" >nul 2>&1
if errorlevel 1 goto game_running
echo [OK] 游戏未运行
exit /b 0

:game_running
echo [warn] 游戏还在运行。请完全退出游戏后再试。
if defined LOG call :logwrite "中止: 游戏仍在运行"
exit /b 1

rem ============================================================
rem  确保版本目录与清单存在
rem ============================================================
:do_ensure_version
if exist "%VJSON%" (
    call :logwrite "版本清单已存在"
    exit /b 0
)
echo [warn] 缺少版本清单: %VJSON%
call :logwrite "缺少版本清单，尝试补齐"
if not exist "%GAMEDIR%" (
    mkdir "%GAMEDIR%" >nul 2>nul
    echo [..] 已创建版本目录
)
if defined PKGJSON if exist "%PKGJSON%" (
    copy /y "%PKGJSON%" "%VJSON%" >nul
    if exist "%VJSON%" (
        echo [OK] 已从分发包复制版本清单
        call :logwrite "已从分发包复制版本清单"
        exit /b 0
    )
)
echo [X] 无法自动生成版本清单。
echo     请手工准备 %VJSON%，或在菜单 6 把分发包目录指向含 versions 的那一层。
call :logwrite "失败: 无法生成版本清单"
exit /b 1

rem ============================================================
rem  构建
rem ============================================================
:do_build
echo === 构建 ===
call :logwrite "---- 构建 ----"
call :logwrite "命令: gradlew.bat build --offline"
rem shader 改过之后 build 目录会留旧副本，不清掉会被打进包里
del /q "%ROOT%\build\resources\main\assets\minecraft\shaders\program\blurArea.fsh" 2>nul
del /q "%ROOT%\build\resources\main\assets\minecraft\shaders\program\blurArea.json" 2>nul
del /q "%ROOT%\build\resources\main\assets\minecraft\shaders\post\blurArea.json" 2>nul
rem Gradle 的 processResources 只增量覆盖、不删旧文件；源码里已删的资源必须在这里先清掉，
rem 否则会残留在 build\resources 里被再次打进 jar。
rd /s /q "%ROOT%\build\resources\main\assets\minecraft\soar\mechvibes" 2>nul
call gradlew.bat build --offline > "%BLDLOG%" 2>&1
if errorlevel 1 goto build_failed
if not exist "%BUILT%" goto build_noprod
call :compute_sha256 "%BUILT%"
echo [OK] 构建产物: %BUILT%
call :logwrite "构建产物: %BUILT%"
call :logwrite "SHA-256 : %SHA256%"
exit /b 0

:build_failed
echo [X] 构建失败。日志末尾：
powershell -NoProfile -Command "Get-Content -LiteralPath '%BLDLOG%' -Tail 30"
call :logwrite "构建失败，见 %BLDLOG%"
exit /b 1

:build_noprod
echo [X] 构建没有产出: %BUILT%
call :logwrite "构建无产物"
exit /b 1

rem ============================================================
rem  缝合：把构建产物里的新类/资源盖到部署 jar 的解包结果上
rem ============================================================
:do_stitch
echo === 缝合 ===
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

rem 已下线的东西，旧包里还留着。xcopy 只覆盖不删除，必须显式清掉。
set "O=%STITCH%\old\me\eldodebug\soar"
del /q "%O%\management\mods\impl\FogBlurMod.class" 2>nul
del /q "%O%\management\mods\impl\MicaGlassMod.class" 2>nul
del /q "%O%\management\mods\impl\ChinaHatMod.class" 2>nul
del /q "%O%\management\mods\impl\HaloMod.class" 2>nul
del /q "%O%\management\mods\impl\AuroraWingsMod.class" 2>nul
del /q "%O%\management\mods\impl\HandOutlineMod.class" 2>nul
rem 告示牌文字裁剪：OptiFine 已自带同样逻辑，源码已删
del /q "%O%\injection\mixin\mixins\tileentity\MixinTileEntitySignRenderer.class" 2>nul
del /q "%O%\gui\mainmenu\impl\MicrosoftLoginScene*.class" 2>nul
del /q "%O%\management\account\microsoft\MicrosoftLoginWindow*.class" 2>nul
rem 内置浏览器：缺 CEF 运行库，功能整个删掉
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

rem 发行隔离：旧包里这些不属于本项目
rem Mechvibes 整个功能已删除（音效包授权为个人使用，不可再分发）
del /q "%O%\management\mods\impl\MechvibesMod*.class" 2>nul
rd /s /q "%O%\management\mods\impl\mechibes" 2>nul
rd /s /q "%STITCH%\old\assets\minecraft\soar\mechvibes" 2>nul
rd /s /q "%STITCH%\new\me\eldodebug\soar\management\mods\impl\mechibes" 2>nul
del /q "%STITCH%\old\assets\minecraft\soar\hitfx\*.*" 2>nul
rd /s /q "%STITCH%\old\assets\minecraft\soar\hitfx" 2>nul
rd /s /q "%STITCH%\old\me\sorihiko" 2>nul
rd /s /q "%STITCH%\old\assets\dangomusic" 2>nul
del /q "%STITCH%\old\firebase.properties" 2>nul
del /q "%O%\gui\mainmenu\impl\TokenLoginScene*.class" 2>nul
rd /s /q "%O%\management\account\token" 2>nul
del /q "%O%\management\mods\impl\HitFXMod.class" 2>nul
del /q "%O%\management\event\impl\EventSelfSound.class" 2>nul

rem 源码目录已删但 build 里会留空目录，jar 会把空壳记进去
rd /s /q "%STITCH%\new\me\eldodebug\soar\mcef" 2>nul
rd /s /q "%STITCH%\new\me\eldodebug\soar\management\download\file" 2>nul
rd /s /q "%STITCH%\old\me\eldodebug\soar\mcef" 2>nul
rd /s /q "%STITCH%\old\me\eldodebug\soar\management\download\file" 2>nul

xcopy /y /e /q /i "%STITCH%\new\me\eldodebug" "%STITCH%\old\me\eldodebug" >nul
xcopy /y /e /q /i "%STITCH%\new\assets\minecraft" "%STITCH%\old\assets\minecraft" >nul
copy /y "%STITCH%\new\META-INF\MANIFEST.MF" "%STITCH%\old\META-INF\MANIFEST.MF" >nul
copy /y "%STITCH%\new\mixins.soar.json" "%STITCH%\old\mixins.soar.json" >nul
copy /y "%STITCH%\new\mixins.soar.refmap.json" "%STITCH%\old\mixins.soar.refmap.json" >nul

rem 根目录那份 LICENSE.txt 是内嵌 mixin 带来的 MIT 文本，会盖住本项目的 LGPL 声明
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
call :compute_sha1 "%STITCH%\stitched.jar"
echo [OK] 缝合完成
call :logwrite "缝合产物 SHA-1: %SHA1%"
exit /b 0

:stitch_no_base
echo [X] 部署 jar 不存在，无法缝合: %LIBJAR%
echo     本脚本只更新已安装的客户端，不做首次安装。
call :logwrite "失败: 部署 jar 不存在"
exit /b 1

:stitch_unpack_old
popd
echo [X] 解包旧部署 jar 失败
call :logwrite "失败: 解包旧部署 jar"
exit /b 1

:stitch_unpack_new
popd
echo [X] 解包构建产物失败
call :logwrite "失败: 解包构建产物"
exit /b 1

:stitch_pack_failed
popd
echo [X] 打包失败
call :logwrite "失败: 打包"
exit /b 1

rem ============================================================
rem  部署
rem ============================================================
:do_deploy
echo === 部署 ===
call :logwrite "---- 部署 ----"
if not exist "%LIBDIR%" (
    mkdir "%LIBDIR%" >nul 2>nul
    if not exist "%LIBDIR%" goto deploy_no_dir
    echo [..] 已创建部署目录: %LIBDIR%
)
rem 时间戳用 powershell 取，中文系统的 %DATE% 带「周二」前缀会把文件名搞乱
set "BKTS="
for /f "usebackq delims=" %%t in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmmss"`) do set "BKTS=%%t"
if not defined BKTS set "BKTS=backup"
if exist "%LIBJAR%" (
    set "BAKFILE=%LIBJAR%.bak-!BKTS!"
    copy /y "%LIBJAR%" "!BAKFILE!" >nul
    if errorlevel 1 goto deploy_backup_failed
    echo [OK] 已备份: !BAKFILE!
    call :logwrite "备份: !BAKFILE!"
) else (
    echo [..] 没有旧 jar，跳过备份
)
copy /y "%STITCH%\stitched.jar" "%LIBJAR%" >nul
if errorlevel 1 goto deploy_copy_failed
for %%f in ("%LIBJAR%") do set "DEPLOYED_SIZE=%%~zf"
call :compute_sha1 "%LIBJAR%"
echo [OK] 已部署: %LIBJAR%
call :logwrite "部署目标: %LIBJAR%"
call :logwrite "部署大小: %DEPLOYED_SIZE% 字节"
call :logwrite "部署 SHA-1: %SHA1%"

call :do_sync_manifest
exit /b 0

:deploy_no_dir
echo [X] 无法创建部署目录: %LIBDIR%
call :logwrite "失败: 无法创建部署目录"
exit /b 1

:deploy_backup_failed
echo [X] 备份失败，未部署。目标: %LIBJAR%
call :logwrite "失败: 备份"
exit /b 1

:deploy_copy_failed
echo [X] 复制失败。原文件备份在 %LIBJAR%.bak-!BKTS!
call :logwrite "失败: 复制，备份在 %LIBJAR%.bak-!BKTS!"
exit /b 1

rem ============================================================
rem  同步版本清单里的 size / sha1
rem ============================================================
:do_sync_manifest
if not exist "%VJSON%" goto manifest_missing
powershell -NoProfile -Command "$p='%VJSON%'; $n='%SOAR_LIB_NAME%-%SOAR_LIB_VERSION%.jar'; $l=[System.IO.File]::ReadAllLines($p); $hit=$false; for($i=0;$i -lt $l.Count;$i++){ if($l[$i] -match [regex]::Escape($n)){ for($j=$i;$j -lt [Math]::Min($i+8,$l.Count);$j++){ if($l[$j] -match '\"size\"'){ $l[$j]=($l[$j] -replace '\d+','%DEPLOYED_SIZE%') }; if($l[$j] -match '\"sha1\"'){ $l[$j]=($l[$j] -replace '[0-9a-f]{40}','%SHA1%') } }; $hit=$true; break } }; if(-not $hit){ exit 2 }; [System.IO.File]::WriteAllLines($p,$l)" >nul 2>&1
if errorlevel 2 goto manifest_nomatch
if errorlevel 1 goto manifest_writefail
echo [OK] 版本清单已同步: size=%DEPLOYED_SIZE% sha1=%SHA1%
call :logwrite "版本清单已同步"
exit /b 0

:manifest_missing
echo [warn] 版本清单不存在，跳过同步: %VJSON%
call :logwrite "警告: 版本清单不存在，跳过同步"
exit /b 0

:manifest_nomatch
echo [warn] 版本清单里找不到 %SOAR_LIB_NAME%-%SOAR_LIB_VERSION%.jar 条目
echo     请手工把 size 改成 %DEPLOYED_SIZE%、sha1 改成 %SHA1%
call :logwrite "警告: 版本清单无对应条目"
exit /b 0

:manifest_writefail
echo [warn] 版本清单写入失败，请手工把 size 改成 %DEPLOYED_SIZE%、sha1 改成 %SHA1%
call :logwrite "警告: 版本清单写入失败"
exit /b 0

rem ============================================================
rem  部署后完整性校验
rem ============================================================
:do_verify
echo === 校验 ===
call :logwrite "---- 校验 ----"
set "VERIFYOK=1"

if not exist "%LIBJAR%" goto verify_no_jar
for %%f in ("%LIBJAR%") do set "NOW_SIZE=%%~zf"
if not "%NOW_SIZE%"=="%DEPLOYED_SIZE%" goto verify_size_mismatch
echo [OK] 大小: %NOW_SIZE% 字节

"%JAREXE%" tf "%LIBJAR%" > "%TEMP%\soar-entries.txt" 2>nul
if errorlevel 1 goto verify_unreadable
set "ENTRIES=0"
for /f "usebackq delims=" %%c in (`powershell -NoProfile -Command "(Get-Content -LiteralPath '%TEMP%\soar-entries.txt').Count"`) do set "ENTRIES=%%c"
del /q "%TEMP%\soar-entries.txt" >nul 2>nul
if "%ENTRIES%"=="0" goto verify_unreadable
echo [OK] 条目: %ENTRIES%
call :logwrite "校验: 大小 %NOW_SIZE% 条目 %ENTRIES%"

rem 关键文件必须在
"%JAREXE%" tf "%LIBJAR%" > "%TEMP%\soar-entries.txt" 2>nul
findstr /i /c:"mixins.soar.json" "%TEMP%\soar-entries.txt" >nul || goto verify_key_missing
findstr /i /c:"mixins.soar.refmap.json" "%TEMP%\soar-entries.txt" >nul || goto verify_key_missing
findstr /i /c:"LICENSE" "%TEMP%\soar-entries.txt" >nul || goto verify_key_missing
del /q "%TEMP%\soar-entries.txt" >nul 2>nul
echo [OK] 关键文件在位
goto verify_json

:verify_json
if not exist "%VJSON%" goto verify_done
findstr /c:"%SHA1%" "%VJSON%" >nul || goto verify_json_stale
echo [OK] 版本清单 sha1 与 jar 一致
goto verify_done

:verify_json_stale
echo [warn] 版本清单里的 sha1 与 jar 不一致，启动器可能认为文件损坏
set "VERIFYOK=0"
goto verify_done

:verify_no_jar
echo [X] 部署后找不到 jar: %LIBJAR%
set "VERIFYOK=0"
goto verify_done

:verify_size_mismatch
echo [X] 大小不一致: 期望 %DEPLOYED_SIZE%，实际 %NOW_SIZE%
set "VERIFYOK=0"
goto verify_done

:verify_unreadable
echo [X] jar 无法读取
del /q "%TEMP%\soar-entries.txt" >nul 2>nul
set "VERIFYOK=0"
goto verify_done

:verify_key_missing
echo [X] jar 里缺少关键文件（mixins 配置或许可文本）
del /q "%TEMP%\soar-entries.txt" >nul 2>nul
set "VERIFYOK=0"

:verify_done
if "%VERIFYOK%"=="1" (
    echo --- 校验通过 ---
    call :logwrite "校验: 通过"
    exit /b 0
)
echo --- 校验未通过 ---
call :logwrite "校验: 未通过"
exit /b 1

rem ============================================================
rem  同步分发包（可选）
rem ============================================================
:do_sync_package
if not defined SOAR_PKG goto pkg_skip
if not exist "%SOAR_PKG%" goto pkg_missing
call :logwrite "---- 同步分发包 ----"
if not exist "%PKGJAR%" goto pkg_copy
copy /y "%LIBJAR%" "%PKGJAR%" >nul
if errorlevel 1 goto pkg_copy_fail
echo [OK] 分发包 jar 已更新

:pkg_copy
if not exist "%PKGJSON%" goto pkg_bat
powershell -NoProfile -Command "$p='%PKGJSON%'; $n='%SOAR_LIB_NAME%-%SOAR_LIB_VERSION%.jar'; $l=[System.IO.File]::ReadAllLines($p); for($i=0;$i -lt $l.Count;$i++){ if($l[$i] -match [regex]::Escape($n)){ for($j=$i;$j -lt [Math]::Min($i+8,$l.Count);$j++){ if($l[$j] -match '\"size\"'){ $l[$j]=($l[$j] -replace '\d+','%DEPLOYED_SIZE%') }; if($l[$j] -match '\"sha1\"'){ $l[$j]=($l[$j] -replace '[0-9a-f]{40}','%SHA1%') } }; break } }; [System.IO.File]::WriteAllLines($p,$l)" >nul 2>&1
if errorlevel 1 (
    echo [warn] 分发包版本清单同步失败
) else (
    echo [OK] 分发包版本清单已同步
)

:pkg_bat
if not exist "%PKGBAT%" goto pkg_done
powershell -NoProfile -Command "$p='%PKGBAT%'; $s=[System.IO.File]::ReadAllText($p); $s=$s -replace '[0-9a-f]{40}','%SHA1%'; [System.IO.File]::WriteAllText($p,$s)" >nul 2>&1
if errorlevel 1 (
    echo [warn] 分发包 install.bat 校验值同步失败
) else (
    echo [OK] 分发包 install.bat 已同步
)

:pkg_done
echo 分发包已更新
call :logwrite "分发包已更新"
exit /b 0

:pkg_copy_fail
echo [warn] 分发包 jar 拷贝失败，跳过后续同步
call :logwrite "警告: 分发包 jar 拷贝失败"
exit /b 0

:pkg_missing
echo [warn] 分发包目录不存在，跳过: %SOAR_PKG%
call :logwrite "分发包目录不存在，跳过"
exit /b 0

:pkg_skip
call :logwrite "未配置分发包，跳过"
exit /b 0

rem ============================================================
rem  汇总
rem ============================================================
:summary
echo.
echo ============================================================
echo   构建完成
echo ============================================================
for %%f in ("%BUILT%") do echo   产物大小 : %%~zf 字节
call :compute_sha256 "%BUILT%"
echo   产物 SHA256: %SHA256%
call :compute_sha1 "%LIBJAR%"
echo   部署 jar   : %LIBJAR%
echo   部署 SHA1  : %SHA1%
echo   版本清单   : %VJSON%
echo   日志       : %LOG%
echo ============================================================
call :logwrite "---- 完成 ----"
call :logwrite "产物 SHA-256: %SHA256%"
goto :eof

rem ============================================================
rem  失败分支
rem ============================================================
:fail_env
echo.
echo [X] 环境检测没通过，什么都没改。
call :logwrite "结果: 失败（环境）"
goto after_action

:fail_game
echo.
echo [X] 游戏还在运行，什么都没改。退出游戏后再试。
call :logwrite "结果: 失败（游戏占用）"
goto after_action

:fail_build
echo.
echo [X] 构建阶段失败，部署 jar 未被改动。
call :logwrite "结果: 失败（构建）"
goto after_action

:fail_stitch
echo.
echo [X] 缝合阶段失败，部署 jar 未被改动。
call :logwrite "结果: 失败（缝合）"
goto after_action

:fail_deploy
echo.
echo [X] 部署阶段失败。
echo     原文件备份在 %LIBJAR%.bak-*，把它改回 %LIBJAR% 即可恢复。
call :logwrite "结果: 失败（部署）"
goto after_action

:fail_verify
echo.
echo [warn] 部署完成但校验没通过，客户端可能起不来。
echo     原文件备份在 %LIBJAR%.bak-*。确认无误后忽略此提示。
call :logwrite "结果: 警告（校验未通过）"
goto after_action

:compute_sha1
set "SHA1="
for /f "usebackq delims=" %%h in (`powershell -NoProfile -Command "(Get-FileHash -Algorithm SHA1 -LiteralPath '%~1').Hash.ToLower()"`) do set "SHA1=%%h"
if not defined SHA1 set "SHA1=unknown"
goto :eof

:compute_sha256
set "SHA256="
for /f "usebackq delims=" %%h in (`powershell -NoProfile -Command "(Get-FileHash -Algorithm SHA256 -LiteralPath '%~1').Hash.ToLower()"`) do set "SHA256=%%h"
if not defined SHA256 set "SHA256=unknown"
goto :eof

:end
echo.
if not defined SOAR_BUILD_ACTION pause
endlocal
