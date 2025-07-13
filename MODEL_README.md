# 语音识别模型下载说明

由于语音识别模型文件较大，无法直接提交到GitHub仓库，我们提供了下载脚本来获取这些模型文件。

## 模型信息

- 模型名称：sherpa-onnx-paraformer-zh-2023-09-14
- 来源：https://huggingface.co/csukuangfj/sherpa-onnx-paraformer-zh-2023-09-14
- 主要文件：
  - model.int8.onnx (约200MB，通过脚本下载)
  - tokens.txt
  - config.yaml
  - am.mvn

## 下载方法

### Windows用户

1. 在项目根目录下运行：
   ```
   download_sherpa_model.bat
   ```

2. 脚本会自动下载模型文件并放置到正确位置：
   ```
   app/src/main/assets/sherpa-onnx-paraformer-zh-2023-09-14/
   ```

### Linux/Mac用户

1. 在项目根目录下运行：
   ```
   bash download_sherpa_model.sh
   ```

2. 脚本会自动下载模型文件并放置到正确位置：
   ```
   app/src/main/assets/sherpa-onnx-paraformer-zh-2023-09-14/
   ```

## 注意事项

- model.int8.onnx文件较大(约200MB)，已被添加到.gitignore中，不会被提交到git仓库
- 首次克隆仓库后，需要运行下载脚本获取完整模型
- 如果下载失败，请检查网络连接或直接从Hugging Face手动下载文件

## 手动下载

如果脚本下载失败，可以通过以下步骤手动下载：

1. 访问 https://huggingface.co/csukuangfj/sherpa-onnx-paraformer-zh-2023-09-14/tree/main
2. 下载必要的文件：model.int8.onnx, tokens.txt, config.yaml, am.mvn
3. 将文件放置到 `app/src/main/assets/sherpa-onnx-paraformer-zh-2023-09-14/` 目录 