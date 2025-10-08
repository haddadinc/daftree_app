@echo off
setlocal

:: تحديد المسار الرئيسي
set PROJECT_PATH=F:\Android_Application\Daftree-3-1

echo Start Deleting Folders form  %PROJECT_PATH% ...

:: حذف المجلد build في الجذر
if exist "%PROJECT_PATH%\build" (
    rmdir /s /q "%PROJECT_PATH%\build"
    echo Delete succeful Folder build
)

:: حذف مجلد .idea
if exist "%PROJECT_PATH%\.idea" (
    rmdir /s /q "%PROJECT_PATH%\.idea"
    echo Delete succeful Folder .idea
)

:: حذف مجلد .gradle
if exist "%PROJECT_PATH%\.gradle" (
    rmdir /s /q "%PROJECT_PATH%\.gradle"
    echo Delete succeful Folder .gradle
)

:: حذف build داخل app
if exist "%PROJECT_PATH%\app\build" (
    rmdir /s /q "%PROJECT_PATH%\app\build"
    echo Delete succeful Folder app\build
)

echo.
echo ✅ Succefull Delete All Folders.
echo.
echo 🚀 Start Cleanig Project (Gradle Clean)...

:: الانتقال إلى مجلد المشروع وتشغيل Gradle Clean
cd /d %PROJECT_PATH%
gradlew clean

echo.
echo ✅ Finish Cleanig Project.
pause
endlocal