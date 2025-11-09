<template>
  <div class="chat-container">
    <!-- 标题栏 -->
    <div class="header">
      <h1>AI 小红书文案助手</h1>
      <div class="session-info">会话 ID: {{ memoryId }}</div>
    </div>

    <!-- 聊天记录区域 -->
    <div class="chat-messages" ref="messagesContainer">
      <div
        v-for="(msg, index) in messages"
        :key="index"
        :class="['message', msg.type]"
      >
        <div class="message-content">
          <div class="message-avatar">
            {{ msg.type === 'user' ? '👤' : '🤖' }}
          </div>
          <div class="message-bubble">
            <div class="message-text" v-html="formatMessage(msg.content)"></div>
            <div class="message-time">{{ formatTime(msg.time) }}</div>
          </div>
        </div>
      </div>
      <div v-if="isLoading" class="message ai">
        <div class="message-content">
          <div class="message-avatar">🤖</div>
          <div class="message-bubble">
            <div class="message-text typing">
              <span></span>
              <span></span>
              <span></span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 输入区域 -->
    <div class="input-area">
      <div class="input-wrapper">
        <textarea
          v-model="inputMessage"
          @keydown.enter.exact.prevent="sendMessage"
          @keydown.shift.enter.exact="inputMessage += '\n'"
          placeholder="输入您的小红书内容或图片描述..."
          rows="3"
          class="input-field"
          :disabled="isLoading"
        ></textarea>
        <button
          @click="sendMessage"
          :disabled="!inputMessage.trim() || isLoading"
          class="send-button"
        >
          发送
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, watch } from 'vue'
import { marked } from 'marked'
import { chatWithSSE } from './api/chat.js'

// 配置 marked
marked.setOptions({
  breaks: true, // 支持 GFM 换行
  gfm: true, // 启用 GitHub Flavored Markdown
})

// 预处理文本，将后端返回的格式转换为标准 Markdown
const preprocessMarkdown = (text) => {
  if (!text) return ''
  
  let processed = text
  
  // 1. 处理特殊格式：###数字.文本###数字.文本 格式（多个标题连在一起）
  // 先分割这种格式：###1.xxx###2.xxx
  processed = processed.replace(/###(\d+)\.([^#]+)(?=###|\n|$)/g, '### $1. $2\n\n')
  
  // 2. 处理主标题格式：1.主标题："内容"
  processed = processed.replace(/(\d+)\.\s*([主标题标题]+)[：:]\s*"([^"]+)"/g, '### $1. $2：\n\n**"$3"**\n')
  
  // 3. 处理标签建议标题：2.标签建议：后面的内容
  processed = processed.replace(/(\d+)\.\s*([标签Tag建议]+)[：:]\s*(.+?)(?=###|\n\n|$)/gs, (match, num, label, content) => {
    // 处理标签列表
    let tags = content.trim()
    // 将连续的标签分开：- #标签1- #标签2 -> - #标签1\n- #标签2
    tags = tags.replace(/-\s*(#[^\s#-]+)\s*-\s*/g, '- $1\n- ')
    // 处理没有连字符的标签： #标签1 #标签2 -> - #标签1\n- #标签2
    // 使用更兼容的方式处理
    tags = tags.split('\n').map(line => {
      // 如果行中包含多个标签但没有列表标记
      if (!line.trim().startsWith('-') && line.includes('#')) {
        // 将多个标签分开
        return line.replace(/(#[^\s#-]+)(\s+)(#[^\s#-]+)/g, '$1\n- $3')
      }
      return line
    }).join('\n')
    // 如果行首不是 - 但包含 #标签，转换为列表项
    tags = tags.replace(/^(?!-)([^#\n]*?)(#[^\s#-]+)/gm, '- $2')
    return `### ${num}. ${label}：\n\n${tags}\n`
  })
  
  // 4. 处理内容部分标题：3.内容文案：内容
  processed = processed.replace(/(\d+)\.\s*([内容文案]+)[：:]\s*(.+?)(?=###|\n---|\n\n\*\*|$)/gs, (match, num, label, content) => {
    return `### ${num}. ${label}：\n\n${content.trim()}\n`
  })
  
  // 5. 处理理由说明标题
  processed = processed.replace(/\*\*([理由说明]+)[：:]\*\*/gi, '### $1：\n')
  processed = processed.replace(/(理由说明[：:]|理由[：:])/gi, '### $1\n')
  
  // 6. 处理分隔线：--- 前后需要空行
  processed = processed.replace(/([^\n])\n---\n([^\n])/g, '$1\n\n---\n\n$2')
  processed = processed.replace(/([^\n])---([^\n])/g, '$1\n\n---\n\n$2')
  processed = processed.replace(/^---$/gm, '\n---\n')
  
  // 7. 修复标题格式：确保 # 和数字之间有空格
  processed = processed.replace(/^(#{1,6})(\d+)\./gm, '$1 $2.')
  
  // 8. 修复标题后的文本：### 1.标题： -> ### 1. 标题：
  processed = processed.replace(/^(#{1,6}\s+\d+\.)([^：\s\n])/gm, '$1 $2')
  
  // 9. 修复没有空格的标题：###标题 -> ### 标题
  processed = processed.replace(/^(#{1,6})([^#\s\n\d])/gm, '$1 $2')
  
  // 10. 处理列表项：数字. 文本（在理由说明部分）
  processed = processed.replace(/^(\d+)\.\s+([思路主标题Tag建议内容]+)[：:]\s*(.+)$/gmi, (match, num, label, content) => {
    // 如果是特定标签，格式化为粗体
    if (['思路', '主标题', 'Tag建议', '内容'].includes(label)) {
      // 处理内容中的引号
      const processedContent = content.replace(/"([^"]+)"/g, '**"$1"**')
      return `${num}. **${label}：** ${processedContent}`
    }
    return match
  })
  
  // 11. 处理标签列表：确保每个标签在单独的行
  processed = processed.replace(/^-\s*(#[^\s#-]+)\s*(#[^\s#-]+)/gm, '- $1\n- $2')
  
  // 12. 处理多个连续的空行，保留最多两个
  processed = processed.replace(/\n{3,}/g, '\n\n')
  
  // 13. 确保标题前后有空行（增加间距）
  processed = processed.replace(/([^\n#])\n(#{1,6})/g, '$1\n\n$2')
  processed = processed.replace(/(#{1,6}[^\n]+)\n([^\n#-])/g, '$1\n\n$2')
  
  // 16. 优化列表项后的换行
  processed = processed.replace(/(\n-\s+[^\n]+)\n([^\n-])/g, '$1\n\n$2')
  
  // 17. 优化段落之间的间距
  processed = processed.replace(/([^\n])\n\n([^\n#-])/g, (match, p1, p2) => {
    // 如果前后都是普通文本，确保有适当间距
    if (!p2.trim().startsWith('#') && !p2.trim().startsWith('-') && !p2.trim().startsWith('*')) {
      return match // 保持双换行
    }
    return match
  })
  
  // 18. 确保标签列表后有空行
  processed = processed.replace(/(-\s+#[^\n]+\n)+([^\n-])/g, (match, tags, next) => {
    if (!next.trim().startsWith('#')) {
      return match.trim() + '\n\n' + next
    }
    return match
  })
  
  // 14. 清理行尾的空格
  processed = processed.replace(/[ \t]+$/gm, '')
  
  // 15. 处理引号内容：如果不在粗体中，添加粗体（使用更兼容的方式）
  // 先标记已经在粗体中的引号
  processed = processed.replace(/\*\*"([^"]+)"\*\*/g, '{{QUOTE_START}}$1{{QUOTE_END}}')
  // 处理其他引号
  processed = processed.replace(/"([^"]+)"/g, '**"$1"**')
  // 恢复标记的引号
  processed = processed.replace(/\{\{QUOTE_START\}\}/g, '**"')
  processed = processed.replace(/\{\{QUOTE_END\}\}/g, '"**')
  
  return processed.trim()
}

// 响应式数据
const memoryId = ref(0)
const messages = ref([])
const inputMessage = ref('')
const isLoading = ref(false)
const messagesContainer = ref(null)
const cancelRequest = ref(null) // 存储取消函数
const currentAiMessage = ref('')

// 生成随机会话 ID
const generateMemoryId = () => {
  return Math.floor(Math.random() * 1000000) + 1
}

// 使用 Markdown 格式化消息内容
const formatMessage = (content) => {
  if (!content) return ''
  
  try {
    // 1. 预处理文本，转换为标准 Markdown
    const preprocessed = preprocessMarkdown(content)
    
    // 2. 使用 marked 将 Markdown 转换为 HTML
    const html = marked.parse(preprocessed)
    
    return html
  } catch (error) {
    console.error('Markdown parsing error:', error)
    console.error('Original content:', content)
    // 如果解析失败，返回原始内容（转义 HTML）
    return content.replace(/</g, '&lt;').replace(/>/g, '&gt;')
  }
}

// 格式化时间
const formatTime = (date) => {
  if (!date) return ''
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  return `${hours}:${minutes}`
}

// 滚动到底部
const scrollToBottom = () => {
  nextTick(() => {
    if (messagesContainer.value) {
      messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
    }
  })
}

// 发送消息
const sendMessage = () => {
  const message = inputMessage.value.trim()
  if (!message || isLoading.value) return

  // 添加用户消息
  messages.value.push({
    type: 'user',
    content: message,
    time: new Date()
  })

  // 清空输入框
  inputMessage.value = ''
  scrollToBottom()

  // 开始加载状态
  isLoading.value = true
  currentAiMessage.value = ''

  // 创建 AI 消息占位
  const aiMessageIndex = messages.value.length
  messages.value.push({
    type: 'ai',
    content: '',
    time: new Date()
  })

  // 取消之前的请求
  if (cancelRequest.value) {
    cancelRequest.value()
  }

  // 通过 SSE 发送消息
  cancelRequest.value = chatWithSSE(
    memoryId.value,
    message,
    // onMessage
    (chunk) => {
      currentAiMessage.value += chunk
      messages.value[aiMessageIndex].content = currentAiMessage.value
      scrollToBottom()
    },
    // onError
    (error) => {
      console.error('SSE Error:', error)
      isLoading.value = false
      
      // 显示更详细的错误信息
      let errorMsg = '抱歉，发生了错误，请稍后重试。'
      if (error && error.message) {
        if (error.message.includes('CORS')) {
          errorMsg = '连接错误：请检查后端服务是否正常运行，以及 CORS 配置是否正确。'
        } else {
          errorMsg = `错误：${error.message}`
        }
      }
      
      messages.value[aiMessageIndex].content = errorMsg
      cancelRequest.value = null
    },
    // onComplete
    () => {
      isLoading.value = false
      cancelRequest.value = null
      scrollToBottom()
    }
  )
}

// 监听消息变化，自动滚动
watch(
  () => messages.value.length,
  () => {
    scrollToBottom()
  }
)

// 组件挂载时初始化
onMounted(() => {
  memoryId.value = generateMemoryId()
  // 可以添加欢迎消息
  messages.value.push({
    type: 'ai',
    content: '你好！我是 AI 小红书文案助手，可以帮助你为小红书内容配上亮眼的标题与文案。请告诉我你的内容或图片描述吧！',
    time: new Date()
  })
})
</script>

<style scoped>
.chat-container {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background: #f5f5f5;
}

.header {
  background: linear-gradient(135deg, #ff6b9d 0%, #ff8fab 100%);
  color: white;
  padding: 20px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.1);
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header h1 {
  font-size: 24px;
  font-weight: 600;
  margin: 0;
}

.session-info {
  font-size: 12px;
  opacity: 0.9;
  background: rgba(255, 255, 255, 0.2);
  padding: 6px 12px;
  border-radius: 12px;
}

.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.chat-messages::-webkit-scrollbar {
  width: 6px;
}

.chat-messages::-webkit-scrollbar-track {
  background: #f1f1f1;
}

.chat-messages::-webkit-scrollbar-thumb {
  background: #ccc;
  border-radius: 3px;
}

.chat-messages::-webkit-scrollbar-thumb:hover {
  background: #aaa;
}

.message {
  display: flex;
  animation: fadeIn 0.3s ease-in;
}

@keyframes fadeIn {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.message.user {
  justify-content: flex-end;
}

.message.ai {
  justify-content: flex-start;
}

.message-content {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  max-width: 75%;
}

.message.user .message-content {
  flex-direction: row-reverse;
}

.message-avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  flex-shrink: 0;
  background: white;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.1);
}

.message-bubble {
  background: white;
  border-radius: 12px;
  padding: 16px 20px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.1);
  position: relative;
  min-width: 200px;
  max-width: 100%;
}

.message.user .message-bubble {
  background: linear-gradient(135deg, #ff6b9d 0%, #ff8fab 100%);
  color: white;
}

.message.ai .message-bubble {
  background: white;
  color: #333;
}

.message-text {
  line-height: 1.85;
  word-wrap: break-word;
  white-space: normal;
  font-size: 15px;
  color: #333;
  letter-spacing: 0.01em;
  text-rendering: optimizeLegibility;
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
}

.message.user .message-text {
  color: rgba(255, 255, 255, 0.95);
}

/* Markdown 段落样式 */
.message-text p {
  margin: 0.8em 0;
  line-height: 1.85;
  word-spacing: 0.05em;
}

.message-text p:first-child {
  margin-top: 0;
}

.message-text p:last-child {
  margin-bottom: 0;
}

/* 段落之间的间距优化 */
.message-text p + p {
  margin-top: 1em;
}

/* 段落和标题之间的间距 */
.message-text p + h1,
.message-text p + h2,
.message-text p + h3,
.message-text p + h4,
.message-text p + h5,
.message-text p + h6 {
  margin-top: 1.5em;
}

/* 标题和段落之间的间距 */
.message-text h1 + p,
.message-text h2 + p,
.message-text h3 + p,
.message-text h4 + p,
.message-text h5 + p,
.message-text h6 + p {
  margin-top: 0.8em;
}

/* Markdown 标题样式 */
.message-text h1,
.message-text h2,
.message-text h3,
.message-text h4,
.message-text h5,
.message-text h6 {
  font-weight: 600;
  margin: 1.2em 0 0.6em 0;
  line-height: 1.5;
  color: #ff6b9d;
  letter-spacing: 0.02em;
}

.message-text h1 {
  font-size: 1.5em;
  border-bottom: 2px solid #ffe0e8;
  padding-bottom: 0.4em;
  margin-top: 1.5em;
}

.message-text h2 {
  font-size: 1.3em;
  border-bottom: 2px solid #ffe0e8;
  padding-bottom: 0.35em;
  margin-top: 1.3em;
}

.message-text h3 {
  font-size: 1.15em;
  margin-top: 1.2em;
  margin-bottom: 0.7em;
  font-weight: 600;
}

.message-text h4 {
  font-size: 1.05em;
  margin-top: 1em;
}

.message.user .message-text h1,
.message.user .message-text h2,
.message.user .message-text h3,
.message.user .message-text h4,
.message.user .message-text h5,
.message.user .message-text h6 {
  color: rgba(255, 255, 255, 0.95);
  border-bottom-color: rgba(255, 255, 255, 0.3);
}

.message-text h1:first-child,
.message-text h2:first-child,
.message-text h3:first-child {
  margin-top: 0;
}

/* 标题之间的间距 */
.message-text h1 + h2,
.message-text h2 + h3,
.message-text h3 + h4 {
  margin-top: 1em;
}

/* Markdown 列表样式 */
.message-text ul,
.message-text ol {
  margin: 1em 0;
  padding-left: 1.8em;
  line-height: 1.85;
}

.message-text ul {
  list-style-type: disc;
}

.message-text ol {
  list-style-type: decimal;
}

.message-text li {
  margin: 0.6em 0;
  line-height: 1.8;
  padding-left: 0.3em;
}

/* 列表项内容优化 */
.message-text li p {
  margin: 0.5em 0;
}

.message-text li:first-child {
  margin-top: 0.4em;
}

.message-text li:last-child {
  margin-bottom: 0.4em;
}

/* 嵌套列表 */
.message-text ul ul,
.message-text ol ol,
.message-text ul ol,
.message-text ol ul {
  margin: 0.5em 0;
  padding-left: 1.5em;
}

/* 列表和段落之间的间距 */
.message-text p + ul,
.message-text p + ol {
  margin-top: 0.8em;
}

.message-text ul + p,
.message-text ol + p {
  margin-top: 1em;
}

/* 标题和列表之间的间距 */
.message-text h1 + ul,
.message-text h1 + ol,
.message-text h2 + ul,
.message-text h2 + ol,
.message-text h3 + ul,
.message-text h3 + ol {
  margin-top: 0.8em;
}

/* Markdown 粗体和斜体 */
.message-text strong {
  font-weight: 600;
  color: #333;
}

.message.user .message-text strong {
  color: rgba(255, 255, 255, 0.95);
}

.message-text em {
  font-style: italic;
}

/* Markdown 代码样式 */
.message-text code {
  background: #f5f5f5;
  color: #e83e8c;
  padding: 2px 6px;
  border-radius: 3px;
  font-size: 0.9em;
  font-family: 'Courier New', monospace;
}

.message.user .message-text code {
  background: rgba(255, 255, 255, 0.2);
  color: rgba(255, 255, 255, 0.95);
}

/* 小红书标签样式 */
/* Markdown 会将 #标签 转换为链接，但我们需要特殊样式 */
.message-text a[href^="#"] {
  display: inline-block;
  background: #ffe0e8;
  color: #ff6b9d;
  padding: 5px 12px;
  border-radius: 16px;
  font-size: 0.9em;
  margin: 4px 6px 4px 0;
  font-weight: 500;
  text-decoration: none;
  border: none;
  transition: all 0.2s;
  line-height: 1.5;
  vertical-align: middle;
}

.message-text a[href^="#"]:hover {
  background: #ffd0dc;
  transform: translateY(-1px);
  box-shadow: 0 2px 6px rgba(255, 107, 157, 0.25);
}

.message.user .message-text a[href^="#"] {
  background: rgba(255, 255, 255, 0.25);
  color: rgba(255, 255, 255, 0.95);
}

.message.user .message-text a[href^="#"]:hover {
  background: rgba(255, 255, 255, 0.35);
  box-shadow: 0 2px 6px rgba(255, 255, 255, 0.2);
}

/* 列表项中的标签样式 */
.message-text ul a[href^="#"],
.message-text ol a[href^="#"] {
  margin: 3px 5px 3px 0;
  display: inline-block;
}

/* 标签容器 - 让标签自动换行（使用更兼容的方式） */
.message-text p a[href^="#"],
.message-text li a[href^="#"] {
  line-height: 1.8;
}

/* 标签组的间距 */
.message-text a[href^="#"] + a[href^="#"] {
  margin-left: 0;
}

.message-text pre {
  background: #f5f5f5;
  padding: 1em;
  border-radius: 6px;
  overflow-x: auto;
  margin: 1em 0;
  line-height: 1.6;
}

.message.user .message-text pre {
  background: rgba(255, 255, 255, 0.15);
}

.message-text pre code {
  background: transparent;
  padding: 0;
  color: inherit;
  font-size: 0.9em;
}

/* Markdown 引用样式 */
.message-text blockquote {
  border-left: 4px solid #ffe0e8;
  padding: 0.8em 1em;
  margin: 1.2em 0;
  color: #666;
  font-style: italic;
  background: rgba(255, 224, 232, 0.1);
  border-radius: 4px;
  line-height: 1.8;
}

.message.user .message-text blockquote {
  border-left-color: rgba(255, 255, 255, 0.3);
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.85);
}

/* 引用内的段落 */
.message-text blockquote p {
  margin: 0.5em 0;
}

.message-text blockquote p:first-child {
  margin-top: 0;
}

.message-text blockquote p:last-child {
  margin-bottom: 0;
}

/* Markdown 链接样式 */
.message-text a {
  color: #ff6b9d;
  text-decoration: none;
  border-bottom: 1px solid transparent;
  transition: border-bottom 0.2s;
}

.message-text a:hover {
  border-bottom-color: #ff6b9d;
}

.message.user .message-text a {
  color: rgba(255, 255, 255, 0.9);
  border-bottom-color: rgba(255, 255, 255, 0.3);
}

.message.user .message-text a:hover {
  border-bottom-color: rgba(255, 255, 255, 0.6);
}

/* Markdown 水平线 */
.message-text hr {
  border: none;
  border-top: 2px solid #ffe0e8;
  margin: 2em 0;
  height: 0;
}

.message.user .message-text hr {
  border-top-color: rgba(255, 255, 255, 0.3);
}

/* 分隔线前后的间距 */
.message-text p + hr,
.message-text h1 + hr,
.message-text h2 + hr,
.message-text h3 + hr {
  margin-top: 2em;
}

.message-text hr + p,
.message-text hr + h1,
.message-text hr + h2,
.message-text hr + h3 {
  margin-top: 2em;
}

/* Markdown 表格样式 */
.message-text table {
  border-collapse: collapse;
  margin: 1em 0;
  width: 100%;
}

.message-text th,
.message-text td {
  border: 1px solid #e0e0e0;
  padding: 0.5em;
  text-align: left;
}

.message-text th {
  background: #f5f5f5;
  font-weight: 600;
}

.message.user .message-text th,
.message.user .message-text td {
  border-color: rgba(255, 255, 255, 0.2);
}

.message.user .message-text th {
  background: rgba(255, 255, 255, 0.15);
}

/* Markdown 图片样式 */
.message-text img {
  max-width: 100%;
  height: auto;
  border-radius: 6px;
  margin: 1em 0;
}


.message-time {
  font-size: 11px;
  opacity: 0.6;
  margin-top: 6px;
  text-align: right;
}

.message.user .message-time {
  text-align: left;
}

/* 打字动画 */
.typing {
  display: flex;
  gap: 4px;
  padding: 8px 0;
}

.typing span {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #999;
  animation: typing 1.4s infinite;
}

.typing span:nth-child(2) {
  animation-delay: 0.2s;
}

.typing span:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes typing {
  0%,
  60%,
  100% {
    transform: translateY(0);
    opacity: 0.7;
  }
  30% {
    transform: translateY(-10px);
    opacity: 1;
  }
}

.input-area {
  background: white;
  border-top: 1px solid #e0e0e0;
  padding: 16px 20px;
  box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.05);
}

.input-wrapper {
  display: flex;
  gap: 12px;
  align-items: flex-end;
  max-width: 1200px;
  margin: 0 auto;
}

.input-field {
  flex: 1;
  border: 2px solid #e0e0e0;
  border-radius: 12px;
  padding: 12px 16px;
  font-size: 14px;
  font-family: inherit;
  resize: none;
  outline: none;
  transition: border-color 0.3s;
}

.input-field:focus {
  border-color: #ff6b9d;
}

.input-field:disabled {
  background: #f5f5f5;
  cursor: not-allowed;
}

.send-button {
  background: linear-gradient(135deg, #ff6b9d 0%, #ff8fab 100%);
  color: white;
  border: none;
  border-radius: 12px;
  padding: 12px 32px;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
  white-space: nowrap;
}

.send-button:hover:not(:disabled) {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(255, 107, 157, 0.4);
}

.send-button:active:not(:disabled) {
  transform: translateY(0);
}

.send-button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .header h1 {
    font-size: 18px;
  }

  .session-info {
    font-size: 10px;
    padding: 4px 8px;
  }

  .message-content {
    max-width: 85%;
  }

  .input-wrapper {
    flex-direction: column;
    align-items: stretch;
  }

  .send-button {
    width: 100%;
  }
}
</style>

