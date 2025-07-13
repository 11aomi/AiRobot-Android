@echo off
:: 下载sherpa-onnx-paraformer-zh-2023-09-14模型并放置到assets目录
:: 作者：AiRobot-Android团队

echo 开始下载sherpa-onnx-paraformer-zh-2023-09-14模型...

:: 定义目录
set ASSETS_DIR=app\src\main\assets
set MODEL_DIR=%ASSETS_DIR%\sherpa-onnx-paraformer-zh-2023-09-14
set TMP_DIR=%TEMP%\sherpa-model-download

:: 定义下载链接
set MODEL_URL=https://huggingface.co/csukuangfj/sherpa-onnx-paraformer-zh-2023-09-14/resolve/main

:: 创建必要的目录
if not exist "%MODEL_DIR%" mkdir "%MODEL_DIR%"
if not exist "%TMP_DIR%" mkdir "%TMP_DIR%"

:: 下载文件
call :download_file model.int8.onnx
call :download_file tokens.txt
call :download_file config.yaml
call :download_file am.mvn

:: 创建.gitignore文件，忽略大文件
echo # 忽略大型模型文件，通过脚本下载 > "%MODEL_DIR%\.gitignore"
echo model.int8.onnx >> "%MODEL_DIR%\.gitignore"

echo 已创建.gitignore文件，model.int8.onnx将被git忽略

:: 清理临时目录
rmdir /s /q "%TMP_DIR%"

echo 模型下载完成！
echo 提示：model.int8.onnx文件较大，已被添加到.gitignore中，不会被提交到git仓库。
echo 其他人需要运行此脚本来下载完整模型。
goto :eof

:download_file
if exist "%MODEL_DIR%\%~1" (
    echo 文件 %~1 已存在，跳过下载
) else (
    echo 正在下载 %~1...
    powershell -Command "Invoke-WebRequest -Uri '%MODEL_URL%/%~1' -OutFile '%TMP_DIR%\%~1'"
    if %ERRORLEVEL% neq 0 (
        echo 下载 %~1 失败
        exit /b 1
    )
    
    :: 移动到目标目录
    move "%TMP_DIR%\%~1" "%MODEL_DIR%\%~1"
    echo %~1 下载完成
)
goto :eof 