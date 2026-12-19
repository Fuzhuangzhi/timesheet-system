# 企业技术人员工时管理系统

前后端分离。后端只提供 HTTP API，PC 端和移动端分别独立启动。

## 目录

| 目录 | 说明 |
|---|---|
| `backend/` | Java Spring Boot 后端，最低 Java 17 |
| `frontend/` | PC 端，Vue 3 |
| `mobile/` | APP 与企业微信小程序，uni-app（Vue 3） |

## 环境

- JDK 17 或更高。编译目标是 Java 17，产物可在 Java 17 上运行。
- Maven 3.8+
- PostgreSQL 16
- Node.js 20+（仅前端）

创建数据库：

```sql
CREATE USER timesheet WITH PASSWORD 'timesheet';
CREATE DATABASE timesheet OWNER timesheet;
CREATE DATABASE timesheet_test OWNER timesheet;
```

可用环境变量覆盖：`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`。

## 启动后端

```bash
cd backend
mvn spring-boot:run
```

默认端口 `8080`。健康检查：`GET /up`。

运行测试：

```bash
cd backend
mvn test
```

## 启动 PC 前端

```bash
cd frontend
npm install
npm run dev
```

浏览器打开 `http://127.0.0.1:5173`。开发服务器会把 `/api` 代理到后端。

## 启动移动端

用 HBuilderX 打开 `mobile/`。APP 与企业微信小程序共用这些页面，请求同一套 `/api/v1`。接口地址在 `mobile/common/api.js`。

## 默认账号

平台管理员：`platform` / `Platform@123`

租户 `demo`：

| 账号 | 密码 | 角色 |
|---|---|---|
| admin | Admin@123 | 系统管理员 |
| liujingli | Admin@123 | 部门负责人 |
| chenchen | Admin@123 | 项目负责人、技术人员 |
| lina | Admin@123 | 技术人员 |

租户 `other` 也有账号 `admin` / `Admin@123`。同一登录名可以出现在不同租户，登录时必须填写租户标识。

演示项目：`PRJ-000001` 工时系统二期。

## 已实现

- 多租户隔离，登录必须带租户标识，平台可开通、停用租户
- 用户、角色、多角色、数据范围、部门
- 项目编号由系统生成，支持多负责人、开始和结束日期
- 工时必须关联项目，提交、两级审批、驳回、撤回
- 列表返回创建人、创建时间、更新人、更新时间
- 导入失败只提供错误详情 Excel 下载，页面不展示逐行原因
- 操作记录可查询和导出，拒绝导入和批量修改删除
- 用户名密码、本地手机验证码、本地微信扫码登录
- 修改密码后旧令牌失效
- 通知、附件、错误日志、监控、统计、大屏和报表接口

## 尚未完成或仅本地模拟

- 短信、微信、企业微信、邮件、飞书、钉钉、群机器人默认是本地实现，不会连接真实通道。未配置客户密钥时，真实驱动会失败，不会假装发送成功。
- 对象存储、FTP、SFTP、共享目录可配置，当前实际上传走本地目录。
- 关键列表 1.5 秒、每秒 200 并发是设计目标，本次没有做该压力测试。
- 审批流程图的可视化编辑器、报表设计器仍是接口和基础页面，没有做成完整拖拽设计器。
- uni-app 源码已提供，本次环境没有用 HBuilderX 或微信开发者工具做真机编译。

## 许可说明

需求草案曾建议复用 solidtime。solidtime 为 AGPL-3.0。本仓库后端是按需求重写的 Java 代码，没有复制 solidtime 源码。若以后合并 solidtime，需要单独评估 AGPL 对网络服务的开源义务。
