[中文](README.md) | [English](README.en.md)

# FeedbackDesk · Complaint handling and customer suggestions

[知华科技 · ZhuaTech](https://www.zhuatech.cn/) · 上海如静知华信息科技有限公司 · v1.0.0 · Spring Boot 4.0.7 · Vue 3 · MySQL 8.4

Customers submit complaints and suggestions in separate queues. Agents track complaints through acceptance, updates, replies and ratings. They can reply to several suggestions at once and track improvements after a case is archived. The interface is in Chinese.

Licensing and customization · WeChat zhuatech / zhuatech2 · [han@zhuatech.cn](mailto:han@zhuatech.cn) · [jack@zhuatech.cn](mailto:jack@zhuatech.cn) · WhatsApp [+86 17521234993](https://wa.me/8617521234993)

[Operations guide in Chinese](docs/operations.md) · [Non-commercial license](LICENSE)

![Complaint queue](docs/images/desk1440.png)

Only the author, current assignee and administrator can read a case or its images. Signed-in users see a daily count and a fixed acknowledgement, with no customer text. Each category has its own follow-up limits. Notifications and overdue reminders stay inside the application. No WeChat sign-in, external messaging, payment or hardware integration is included.

## Run locally

Node.js 24.19 · Docker Compose v2

```sh
node scripts/init-env.js
docker compose up -d --build --wait --wait-timeout 300
```

Sign into the [staff portal](http://127.0.0.1:4420/admin.html) as admin with ADMIN_PASSWORD from the generated .env file. Change it, create agent and customer accounts and assign categories. Open the [customer portal](http://127.0.0.1:4420/) in a separate browser profile. Set up HTTPS and secure cookies before exposing the service.

## Screenshots with fictional records

![Case history](docs/images/history.png)

![Suggestions](docs/images/suggestions.png)

![Batch reply](docs/images/batch.png)

![Adoption and thanks](docs/images/progress.png)

![Category breakdown](docs/images/stats.png)

| File a complaint | Follow up | Mobile thread |
| --- | --- | --- |
| ![File a complaint](docs/images/complaint.png) | ![Follow up](docs/images/follow.png) | ![Mobile thread](docs/images/phone-thread.png) |

| Suggest an improvement | My suggestions | Acknowledgements |
| --- | --- | --- |
| ![Suggest an improvement](docs/images/suggest.png) | ![My suggestions](docs/images/ideas.png) | ![Acknowledgements](docs/images/gratitude.png) |

[Laptop](docs/images/desk1366.png) · [Mobile queue](docs/images/desk360.png) · [My complaints](docs/images/mine390.png) · [Customer view](docs/images/mine1440.png) · [Improvement](docs/images/adopt.png) · [Mobile reply](docs/images/phone-reply.png) · [Inbox](docs/images/inbox.png) · [Routing rules](docs/images/projects.png) · [Accounts](docs/images/people.png) · [Audit](docs/images/audit.png) · [Duplicate category](docs/images/conflict.png) · [Retry](docs/images/retry.png)

Independently implemented with reference to the [public description](https://www.sekahui.com/introduce/com_and_sug.php). [CI](.github/workflows/check.yml) · [Tests](test)

## Support and terms

Include versions, steps and sanitized screenshots in [issues](https://github.com/zhuatech-han/zhuatech-feedbackdesk/issues). Include regression tests with contributions. Report security concerns privately to [han@zhuatech.cn](mailto:han@zhuatech.cn).

The source is available for personal study, technical research and non-commercial exchange. Commercial use, enterprise deployment and custom development require prior written authorization. Provided as is without warranty under the [ZhuaTech Non-Commercial Source License](LICENSE). [Third-party terms](vendor/README.md) remain in effect. Design process adapted from [unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky (@heydamir), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).


| WeChat zhuatech | WeChat zhuatech2 |
| --- | --- |
| <img src="public/brand/wechat-zhuatech.png" width="180" alt="WeChat zhuatech"> | <img src="public/brand/wechat-zhuatech2.png" width="180" alt="WeChat zhuatech2"> |
