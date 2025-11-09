# AI 小红书文案助手

一个基于 Vue3 的 AI 小红书文案生成助手，通过聊天室风格界面与 AI 进行实时对话。

## 功能特性

- 💬 聊天室风格界面
- 🔄 实时 SSE 流式对话
- 📱 响应式设计，支持移动端
- 🎨 现代化 UI 设计

## 技术栈

- Vue 3
- Vite
- Axios
- Server-Sent Events (SSE)

## 快速开始

### 安装依赖

```bash
npm install
```

### 启动开发服务器

```bash
npm run dev
```

应用将在 `http://localhost:3000` 启动

### 构建生产版本

```bash
npm run build
```

## 后端接口

确保后端服务运行在 `http://localhost:8081`

接口地址：`GET /api/ai/chat?memoryId={memoryId}&message={message}`

## 项目结构

```
.
├── src/
│   ├── api/
│   │   └── chat.js          # SSE API 封装
│   ├── App.vue              # 主组件
│   ├── main.js              # 应用入口
│   └── style.css            # 全局样式
├── index.html               # HTML 入口
├── package.json             # 项目配置
└── vite.config.js           # Vite 配置
```

## 使用说明

1. 打开应用后，系统会自动生成一个会话 ID
2. 在输入框中输入您的小红书内容或图片描述
3. 点击发送或按 Enter 键发送消息
4. AI 会通过 SSE 实时返回生成的文案内容

