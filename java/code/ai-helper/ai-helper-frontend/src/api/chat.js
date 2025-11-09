/**
 * SSE 聊天 API（使用 fetch + ReadableStream 实现，更好地支持 CORS）
 * @param {number} memoryId - 会话 ID
 * @param {string} message - 用户消息
 * @param {Function} onMessage - 接收消息的回调函数
 * @param {Function} onError - 错误处理回调
 * @param {Function} onComplete - 完成回调
 * @returns {Function} 返回一个取消函数
 */
export function chatWithSSE(memoryId, message, onMessage, onError, onComplete) {
  const baseURL = 'http://localhost:8081/api'
  const url = `${baseURL}/ai/chat?memoryId=${memoryId}&message=${encodeURIComponent(message)}`
  
  let isCancelled = false
  let hasReceivedData = false
  let reader = null
  
  // 使用 fetch 替代 EventSource，更好地支持 CORS
  // 注意：由于后端使用了 allowCredentials(true)，必须使用 credentials: 'include'
  // 简化 headers 以避免触发 OPTIONS 预检请求
  // 'Accept' 是简单请求头，不会触发预检
  fetch(url, {
    method: 'GET',
    headers: {
      'Accept': 'text/event-stream',
      // 移除 Cache-Control，因为它可能触发预检请求
      // 浏览器会自动处理缓存
    },
    credentials: 'include', // 必须与后端的 allowCredentials(true) 配合
    mode: 'cors', // 明确指定 CORS 模式
    cache: 'no-cache', // 使用 fetch 的 cache 选项而不是 header
  })
    .then(response => {
      // 检查响应状态
      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status} ${response.statusText}`)
      }
      
      // 检查 Content-Type（SSE 应该是 text/event-stream）
      const contentType = response.headers.get('content-type')
      if (contentType && !contentType.includes('text/event-stream')) {
        console.warn('Unexpected Content-Type:', contentType, 'Expected: text/event-stream')
      }
      
      if (!response.body) {
        throw new Error('ReadableStream not supported in this browser')
      }
      
      reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      
      // 清理数据：移除所有 SSE 格式标记和 "data:" 字符串
      const cleanData = (text) => {
        if (!text) return ''
        
        let cleaned = text
        
        // 方法1: 按行处理标准 SSE 格式
        const lines = cleaned.split(/\r?\n/)
        let result = ''
        
        for (const line of lines) {
          const trimmed = line.trim()
          if (!trimmed) continue // 跳过空行
          
          // 跳过 SSE 注释行
          if (trimmed.startsWith(':')) {
            continue
          }
          
          // 处理 SSE 格式：data: xxx 或 data:xxx
          if (trimmed.startsWith('data:')) {
            // 移除 'data:' 前缀（可能后面有空格也可能没有）
            const afterData = trimmed.slice(5).trimStart()
            if (afterData) {
              result += afterData
            }
          } else {
            // 非标准格式，直接添加
            result += trimmed
          }
        }
        
        // 方法2: 如果结果中仍然包含 "data:"，可能是数据被拼接在一起了
        // 移除所有出现的 "data:" 字符串（包括空格变体）
        // 使用正则表达式匹配 "data:" 后跟可选空格和内容的情况
        result = result.replace(/data:\s*/g, '') // 移除所有 "data:" 和后面的空格
        
        // 方法3: 处理特殊情况，如 "data:data:" 这样的重复
        result = result.replace(/data:/g, '') // 再次确保移除所有残留的 "data:"
        
        return result
      }
      
      const readStream = () => {
        if (isCancelled) {
          if (reader) {
            reader.cancel()
          }
          return
        }
        
        reader.read().then(({ done, value }) => {
          if (isCancelled) {
            return
          }
          
          if (done) {
            // 流结束，处理剩余缓冲区数据
            if (buffer.trim()) {
              const cleaned = cleanData(buffer)
              if (cleaned) {
                hasReceivedData = true
                if (onMessage) {
                  onMessage(cleaned)
                }
              }
            }
            
            if (hasReceivedData) {
              if (onComplete) {
                onComplete()
              }
            } else {
              if (onError) {
                onError(new Error('Stream ended without data'))
              }
            }
            return
          }
          
          // 解码数据
          buffer += decoder.decode(value, { stream: true })
          
          // 处理缓冲区：查找完整的行（以换行符结束）
          const lines = buffer.split(/\r?\n/)
          
          // 保留最后一行（可能不完整）
          buffer = lines.pop() || ''
          
          // 处理完整的行
          if (lines.length > 0) {
            const completeLines = lines.join('\n')
            const cleaned = cleanData(completeLines)
            
            if (cleaned) {
              hasReceivedData = true
              
              // 发送清理后的增量数据（不是累积数据）
              if (onMessage) {
                onMessage(cleaned)
              }
            }
          }
          
          // 继续读取
          readStream()
        }).catch(error => {
          if (!isCancelled) {
            if (onError) {
              onError(error)
            }
          }
        })
      }
      
      readStream()
    })
    .catch(error => {
      if (!isCancelled) {
        // 提供更详细的错误信息
        let errorMessage = error.message || 'Unknown error'
        
        // 检查是否是 CORS 错误
        if (error.name === 'TypeError' && (error.message.includes('Failed to fetch') || error.message.includes('NetworkError'))) {
          errorMessage = 'CORS 错误：OPTIONS 预检请求失败。\n\n可能的原因：\n1. 后端没有正确处理 OPTIONS 请求\n2. 后端 CORS 配置中缺少 OPTIONS 方法\n3. 后端服务未运行或无法访问\n\n请检查：\n- 后端服务是否运行在 http://localhost:8081\n- 后端 CORS 配置是否包含 OPTIONS 方法\n- 浏览器 Network 标签页中 OPTIONS 请求的响应'
          console.error('CORS Error Details:', {
            url,
            method: 'GET',
            error: error.message,
            errorName: error.name,
            stack: error.stack,
            suggestion: '请检查后端是否正确处理 OPTIONS 预检请求'
          })
        }
        
        if (onError) {
          onError(new Error(errorMessage))
        }
      }
    })
  
  // 返回取消函数
  return () => {
    isCancelled = true
    if (reader) {
      reader.cancel().catch(() => {
        // 忽略取消时的错误
      })
    }
  }
}

