// 统一的 API 客户端。
// 直播业务接口挂在 /ganlive/api/ 下（主 nginx 剥掉 /ganlive/api/ 前缀后转到 8082 的 /api/）。
// 账号接口属于独立的 sys 服务，统一从同域 /api/sys/ 进入。
const BASE = '/ganlive/api'
const SYS_BASE = '/api/sys'

/**
 * 发 JSON 请求；非 2xx 抛 Error（带 status，message 是后端的 {message}）。
 */
export async function request(url, { method = 'GET', body } = {}) {
  const init = {
    method,
    credentials: 'same-origin', // 带上 HttpOnly 的 gansys_token
    headers: {},
  }
  if (body !== undefined) {
    init.headers['Content-Type'] = 'application/json'
    init.body = JSON.stringify(body)
  }

  const response = await fetch(url, init)
  const text = await response.text()
  let data = null
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      data = text
    }
  }
  if (!response.ok) {
    const error = new Error((data && data.message) || `请求失败（${response.status}）`)
    error.status = response.status
    throw error
  }
  return data
}

/** ganlive 的直播业务接口。 */
export function api(path, options) {
  return request(BASE + path, options)
}

/** 全站账号服务（登录、登出、当前用户等）。 */
export function sysApi(path, options) {
  return request(SYS_BASE + path, options)
}
