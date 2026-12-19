const BASE = 'http://127.0.0.1:8080'

export function clientName() {
  // #ifdef MP-WEIXIN
  return 'miniapp'
  // #endif
  return 'app'
}

export function request(path, method, data, client) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: BASE + path,
      method: method || 'GET',
      data,
      header: {
        'Content-Type': 'application/json',
        'X-Client': client || clientName(),
        Authorization: uni.getStorageSync('token') ? 'Bearer ' + uni.getStorageSync('token') : ''
      },
      success(res) {
        if (res.statusCode >= 400) reject(new Error((res.data && res.data.error && res.data.error.message) || '请求失败'))
        else resolve(res.data)
      },
      fail(err) { reject(err) }
    })
  })
}

export function requireLogin() {
  if (!uni.getStorageSync('token')) uni.reLaunch({ url: '/pages/login/login' })
}
