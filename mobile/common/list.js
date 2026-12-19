import { request } from './api.js'

const BASE = 'http://127.0.0.1:8080'

function authHeader() {
  return {
    Authorization: uni.getStorageSync('token') ? 'Bearer ' + uni.getStorageSync('token') : '',
    'X-Client': 'app'
  }
}

export function exportList(list) {
  return new Promise((resolve, reject) => {
    uni.downloadFile({
      url: BASE + '/api/v1/lists/' + list + '/export',
      header: authHeader(),
      success: (res) => {
        if (res.statusCode >= 400) reject(new Error('导出失败'))
        else {
          uni.showToast({ title: '已导出' })
          resolve(res)
        }
      },
      fail: reject
    })
  })
}

export function importList(list) {
  return new Promise((resolve, reject) => {
    uni.chooseFile({
      count: 1,
      success: (chosen) => {
        const path = chosen.tempFilePaths[0]
        uni.uploadFile({
          url: BASE + '/api/v1/lists/' + list + '/import',
          filePath: path,
          name: 'file',
          header: authHeader(),
          success: (res) => {
            const body = JSON.parse(res.data || '{}')
            if (res.statusCode >= 400) reject(new Error(body.error?.message || '导入失败'))
            else resolve(body)
          },
          fail: reject
        })
      },
      fail: reject
    })
  })
}

export async function batchDelete(list, ids) {
  return request('/api/v1/lists/' + list + '/batch-delete', 'POST', { ids, confirmed: true })
}

export async function batchUpdate(list, ids, changes) {
  return request('/api/v1/lists/' + list + '/batch-update', 'POST', { ids, changes })
}
