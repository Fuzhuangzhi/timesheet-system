# 移动端

本目录是 uni-app（Vue 3）源码，同一套页面用于 APP 和企业微信小程序。

- APP 请求头 `X-Client: app`
- 企业微信小程序请求头可改为 `miniapp`，登录走 `/api/v1/auth/wecom-login`
- 接口地址默认 `http://127.0.0.1:8080`，发布前改 `common/api.js`

用 HBuilderX 打开本目录即可运行。企业微信小程序的真实 appid 由客户配置，仓库中留空。
