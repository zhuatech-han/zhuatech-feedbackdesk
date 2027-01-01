[中文](README.md) | [English](README.en.md)

# FeedbackDesk · 知华投诉建议处理系统

[知华科技 · ZhuaTech](https://www.zhuatech.cn/) · 上海如静知华信息科技有限公司 · v1.0.0 · Spring Boot 4.0.7 · Vue 3 · MySQL 8.4

顾客从「我的投诉」或「我的建议」提交文字和图片。投诉按分类交给经办人，受理后记录进度、答复和评价。建议可合并选中、分别答复，并持续跟踪采纳、实施与落实情况。

**商业授权与定制开发** · WeChat zhuatech / zhuatech2 · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · WhatsApp [+86 17521234993](https://wa.me/8617521234993)

[部署与操作手册](docs/operations.md) · [非商用许可](LICENSE)

![投诉处理](docs/images/desk1440.png)

原单和图片仅提交人、当前经办人和管理员可见。匿名致谢仅向登录用户展示每日数量与固定文案。追诉期限与次数按分类设置，超时提醒、状态变更和评价使用站内通知。没有接入微信登录、外部消息、支付或硬件。

## 本机启动

Node.js 24.19 · Docker Compose v2

```sh
node scripts/init-env.js
docker compose up -d --build --wait --wait-timeout 300
```

打开[管理端](http://127.0.0.1:4420/admin.html)，账号为 admin，初始密码见本机 .env 的 ADMIN_PASSWORD。改密后创建经办人、顾客和反馈分类。另开独立浏览器会话进入[顾客端](http://127.0.0.1:4420/)。对外部署前配置 HTTPS 与安全 Cookie。

## 实测界面 · 虚构数据

![追诉与答复](docs/images/history.png)

![建议处理](docs/images/suggestions.png)

![批量答复](docs/images/batch.png)

![采纳与致谢](docs/images/progress.png)

![分类统计](docs/images/stats.png)

| 图文投诉 | 追诉 | 手机答复 |
| --- | --- | --- |
| ![图文投诉](docs/images/complaint.png) | ![追诉](docs/images/follow.png) | ![手机答复](docs/images/phone-thread.png) |

| 新建建议 | 我的建议 | 匿名致谢 |
| --- | --- | --- |
| ![新建建议](docs/images/suggest.png) | ![我的建议](docs/images/ideas.png) | ![匿名致谢](docs/images/gratitude.png) |

[笔记本视图](docs/images/desk1366.png) · [手机处理](docs/images/desk360.png) · [我的投诉](docs/images/mine390.png) · [顾客端](docs/images/mine1440.png) · [改进记录](docs/images/adopt.png) · [手机答复表单](docs/images/phone-reply.png) · [站内通知](docs/images/inbox.png) · [分类分派](docs/images/projects.png) · [人员账号](docs/images/people.png) · [审计](docs/images/audit.png) · [分类重名](docs/images/conflict.png) · [失败重试](docs/images/retry.png)

参考[公开功能说明](https://www.sekahui.com/introduce/com_and_sug.php)独立实现。[构建检查](.github/workflows/check.yml) · [验收脚本](test)

## 授权与联系

[问题反馈](https://github.com/zhuatech-han/zhuatech-feedbackdesk/issues)请附版本、复现步骤和脱敏截图。贡献代码请附回归测试。安全问题请私下联系 [han@zhuatech.cn](mailto:han@zhuatech.cn)。

源码公开、非商业使用。软件按现状提供，使用条件及免责声明见 [LICENSE](LICENSE)，第三方版权与许可见 [Wind 资源说明](vendor/README.md)。界面设计流程参考 [unslop](https://github.com/heydamir/unslop)，Damir Sokolovsky（@heydamir），[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)。

本系统由知华科技（上海如静知华信息科技有限公司）提供公开源码学习版本，主要用于个人学习、技术研究与非商业交流。未经书面授权不得商用。企业信息化建设、中小企业数字化转型、中小企业 AI 转型、私有化部署、软件外包、软件项目外包、软件实施、FDE 外包、OPC 技术支持及深度定制开发，请访问知华科技官网 <https://www.zhuatech.cn/>，或添加微信 zhuatech、zhuatech2 咨询。

**商业授权或深度定制开发请联系知华科技**

| 微信 zhuatech | 微信 zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="微信 zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="微信 zhuatech2"> |
