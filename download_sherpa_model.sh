#!/bin/bash

# 下载sherpa-onnx-paraformer-zh-2023-09-14模型并放置到assets目录
# 作者：AiRobot-Android团队

set -e  # 遇到错误立即退出

# 定义颜色输出
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# 定义目录
ASSETS_DIR="app/src/main/assets"
MODEL_DIR="${ASSETS_DIR}/sherpa-onnx-paraformer-zh-2023-09-14"
TMP_DIR="/tmp/sherpa-model-download"

# 定义下载链接
MODEL_URL="https://huggingface.co/csukuangfj/sherpa-onnx-paraformer-zh-2023-09-14/resolve/main"

# 定义需要下载的文件列表
FILES=(
  "model.int8.onnx"
  "tokens.txt"
  "config.yaml"
  "am.mvn"
)

# 创建必要的目录
mkdir -p "${MODEL_DIR}"
mkdir -p "${TMP_DIR}"

echo -e "${YELLOW}开始下载sherpa-onnx-paraformer-zh-2023-09-14模型...${NC}"

# 下载文件
for file in "${FILES[@]}"; do
  if [ -f "${MODEL_DIR}/${file}" ]; then
    echo -e "${GREEN}文件 ${file} 已存在，跳过下载${NC}"
  else
    echo -e "${YELLOW}正在下载 ${file}...${NC}"
    curl -L "${MODEL_URL}/${file}" -o "${TMP_DIR}/${file}" || {
      echo -e "${RED}下载 ${file} 失败${NC}"
      exit 1
    }
    
    # 移动到目标目录
    mv "${TMP_DIR}/${file}" "${MODEL_DIR}/${file}"
    echo -e "${GREEN}${file} 下载完成${NC}"
  fi
done

# 创建.gitignore文件，忽略大文件
cat > "${MODEL_DIR}/.gitignore" << EOF
# 忽略大型模型文件，通过脚本下载
model.int8.onnx
EOF

echo -e "${GREEN}已创建.gitignore文件，model.int8.onnx将被git忽略${NC}"

# 清理临时目录
rm -rf "${TMP_DIR}"

echo -e "${GREEN}模型下载完成！${NC}"
echo -e "${YELLOW}提示：model.int8.onnx文件较大，已被添加到.gitignore中，不会被提交到git仓库。${NC}"
echo -e "${YELLOW}其他人需要运行此脚本来下载完整模型。${NC}" 