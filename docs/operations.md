# FeedbackDesk 1.0.0 部署与操作

[中文](../README.md) · [English](../README.en.md) · [许可](../LICENSE)

## 从发行文件启动

将 ZIP 和 SHA256SUMS 放在同一目录，运行 `shasum -a 256 -c SHA256SUMS`。校验通过后解压，在项目根目录执行下列命令。需要 Node.js 24.19、Docker Compose v2 和构建所需的镜像及依赖下载权限。已有 .env 时跳过初始化。

```sh
node scripts/init-env.js
docker compose up -d --build --wait --wait-timeout 300
docker compose ps
curl -fsS http://127.0.0.1:4420/api/health
```

默认仅监听本机 4420。端口占用时可在首次初始化前用 `WEB_PORT=4421 node scripts/init-env.js`。MySQL 8.4 数据在当前 Compose 项目的 feedback_db 卷中，Flyway 首次启动建表。只运行一个后端实例，使用进程内会话。重启后需重新登录。停机用 `docker compose down`，不要加删除卷的选项。排查启动失败可用 `docker compose logs --tail=80 backend mysql`，对外提供日志前先脱敏。

[管理端](http://127.0.0.1:4420/admin.html)首次以 admin 和 .env 的 ADMIN_PASSWORD 登录。完成改密后重新登录，已存在的管理账号不随 .env 重置。保护 .env、数据库、备份和导出的明细。密码至少 10 个字符，最多 72 个 UTF-8 字节。不要把真实客户数据用于演示。正式提供远程访问前，先完成商业授权、域名与 HTTPS 反向代理配置，将 COOKIE_SECURE 改为 true 并重建后端，核对安全 Cookie 和访问限制。保留同源根路径，数据库和后端端口不对外开放。

## 初始设置

1. 在「人员账号」创建经办人与顾客，分别交付初始密码，提醒首次登录后改密。经办人用管理入口，顾客用[顾客入口](http://127.0.0.1:4420/)。同浏览器会话共用身份，多角色演示请分开浏览器配置。
2. 在「反馈分类」设置名称、在岗负责人、追诉天数（1–365）、次数（0–100）、答复催办时限（1–720 小时）和开放状态。单据保留提交时的分类与规则。修改分类影响后续提交。停用后不再接收新单。
3. 管理员可查看全部单据、配置、转派、致谢与审计。经办人只能办理分派给自己的单据。转派后旧经办人的相关站内通知被移除，再次请求原单、图片、导出均按当前权限校验。已下载文件或已打开页面的本地副本无法远程收回。
4. 停用经办人前先调整开放分类并转派未归档记录。冻结或改密使已有会话失效。再次启用需要重新登录。保管好唯一管理员密码。

## 顾客反馈与经办

- 在「我的投诉」发起投诉，或在「我的建议」提出建议。选分类、填标题（最多 90 字符）和正文（最多 2000 字符）。可选一张 PNG 或 JPEG，最多 2 MiB，单边不超过 4096 像素，总计不超过 800 万像素。后台重编码为 JPEG，透明区域转白。请先遮盖与处理无关的个人信息。
- 提交即按分类分派。待受理时可补充。经办人从「投诉处理」或「建议处理」打开单据，受理后可多次记录跟进，再正式答复。跟进、答复、改进说明均对提交人可见。答复前超时会催办一次，受理或跟进不会延长本轮期限。
- 首次受理开始计算追诉期限，以北京时间为准。跟进中或已答复均可追诉。答复后追诉开启新一轮答复计时，仍沿用原追诉截止时间。已用完次数或到达期限时禁止追诉，留待经办人回答最后一次补充。已答复且到期的记录约每 30 秒扫描归档，每批最多 200 条。
- 已答复或已自动归档的记录允许一次 1–5 分评价，须填写意见。评价立即归档。历史按最新优先，每页 12 条。站内通知按收件人隔离，约 20 秒刷新未读数，打开通知即标记已读。点击刷新查看最新状态。未接入外部微信或短信。
- 「建议处理」可在当前页勾选 2–8 条跟进中的建议，输入一条共用文字分别答复。切换页码或刷新会清空选择。任何单据权限或状态不符，整批回滚。避免在共用答复中填入个人信息。
- 建议受理后可在「改进」记录采纳、实施、落实，也可暂缓后重新采纳。服务归档后仍可更新未落实的改进。管理员可以对已答复或已归档的建议致谢、撤下。登录用户仅见按日汇总的条数和固定致谢语。追诉自动撤下该单致谢。
- 「分类统计」按反馈类型和分类名称汇总当前权限内记录，评分只平均已评价单。列表查询按标题、编号数字、分类、提交人或负责人过滤。导出使用已经查询的条件，提供含正文和有图标记的 CSV，不含图片二进制，单次最多一万条事件。请用 UTF-8 文本方式导入，妥善限制转发。操作日志不写正文或密码。
- 失败后先查看提示。提交结果不明时先刷新并按标题核实，再决定是否重试。重复受理与重复答复由事务校验拦截。新建和普通跟进没有全局去重。

## 备份、恢复、升级

备份前停止写入，保留备份与同名 .sha256 文件。完成后将两者分开妥善存放。升级前记录当前版本和环境配置。恢复时使用独立目录或 Compose 项目、未使用过的卷及新端口。

```sh
docker compose stop web backend
node scripts/database.js backup
docker compose up -d --wait
```

使用同版本空库，替换下方备份路径。目标库不得含任何表。不要提前启动后端。

```sh
WEB_PORT=19001 node scripts/init-env.js .env.restore
export COMPOSE_PROJECT_NAME=feedback_restore FEEDBACK_ENV=.env.restore
docker compose --env-file .env.restore up -d --wait mysql
node scripts/database.js restore-new backups/feedbackdesk-TIMESTAMP.sql
docker compose --env-file .env.restore up -d --build --wait
unset COMPOSE_PROJECT_NAME FEEDBACK_ENV
```

恢复后使用原数据库中的账号密码核对总数、图片、通知和操作日志。校验失败或目标非空时请保留现状，检查来源后另建空白环境。升级验证失败时用原版本和升级前备份恢复到独立环境，核对后再切换访问入口。

## 自动验收

仅在全新临时环境运行。根目录的 Playwright 脚本会写入虚构账号和记录。默认使用 Edge，以下示例改用 Chromium。Java 单测、Spotless、Vue 格式检查、ESLint 和生产构建在镜像构建时执行。

```sh
npm ci --ignore-scripts
npx playwright install chromium
npm run verify
WEB_PORT=18901 node scripts/init-env.js .env.qa
export COMPOSE_PROJECT_NAME=feedback_qa FEEDBACK_ENV=.env.qa
docker compose --env-file .env.qa up -d --build --wait --wait-timeout 300
CHANNEL=chromium npm test
docker compose --env-file .env.qa down
unset COMPOSE_PROJECT_NAME FEEDBACK_ENV
```

测试截图在 review/screens。重新建样须使用新的空白测试卷。生产环境禁用测试账号与样例数据。
