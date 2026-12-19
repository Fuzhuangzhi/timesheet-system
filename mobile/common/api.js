const BASE = 'http://127.0.0.1:8080'
let memoryToken = ''

export function currentToken() {
  return memoryToken || uni.getStorageSync('token')
}

export function saveToken(token, remember) {
  memoryToken = token
  if (remember) uni.setStorageSync('token', token)
  else uni.removeStorageSync('token')
}

export function clearToken() {
  memoryToken = ''
  uni.removeStorageSync('token')
}

export function clientType() {
  // #ifdef MP-WEIXIN
  return 'wecom'
  // #endif
  return uni.getStorageSync('client') || 'app'
}

export function request(path, method, data, client) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: BASE + path,
      method: method || 'GET',
      data,
      header: {
        'Content-Type': 'application/json',
        'X-Client': client || clientType(),
        Authorization: currentToken() ? 'Bearer ' + currentToken() : ''
      },
      success(res) {
        if (res.statusCode === 401) {
          clearToken()
          uni.reLaunch({ url: '/pages/login/login' })
        }
        if (res.statusCode >= 400) reject(new Error((res.data && res.data.error && res.data.error.message) || '请求失败'))
        else resolve(res.data)
      },
      fail() { reject(new Error('网络异常，请稍后重试')) }
    })
  })
}

export function upload(path, filePath) {
  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: BASE + path,
      filePath,
      name: 'file',
      header: {
        'X-Client': clientType(),
        Authorization: currentToken() ? 'Bearer ' + currentToken() : ''
      },
      success(res) {
        let body = {}
        try { body = JSON.parse(res.data) } catch (e) {}
        if (res.statusCode >= 400) reject(new Error((body.error && body.error.message) || '上传失败'))
        else resolve(body)
      },
      fail() { reject(new Error('上传失败')) }
    })
  })
}
