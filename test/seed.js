import { client, password, checks, pause } from "./client.js";
const a = client(),
  c = client(),
  h = client();
await a.login();
const ids = [];
for (const [login, label, kind] of [
  ["support", "林青", "agent"],
  ["tech", "周远", "agent"],
  ["river", "陈晓禾", "customer"],
  ["lake", "许晨", "customer"],
]) {
  ids.push((await a.cmd("账号", { login, label, kind, password })).id);
}
const projects = [];
for (const [i, name] of [
  "设备使用",
  "安装调试",
  "配送进度",
  "售后维修",
  "账号服务",
  "发票申请",
  "培训安排",
  "退换申请",
  "产品选型",
  "技术支持",
].entries()) {
  projects.push(
    (
      await a.cmd("分类", {
        name,
        handler: ids[i === 9 ? 1 : 0],
        days_limit: 7,
        quota: 3,
        hours_limit: 24,
        enabled: 1,
      })
    ).id,
  );
}
await c.login("river", password, "customer");
await h.login("support", password);
const complaints = [
  ["开机后频繁断电", "使用五分钟后会自动断电，已换过插座。"],
  ["安装支架松动", "安装第二天出现明显晃动。"],
  ["未按约定时段配送", "已预约上午，下午仍未收到货。"],
  ["送修后外壳出现划痕", "寄回时发现右侧有一道划痕。"],
  ["会员权益未同步", "迁移后无法领取本月权益。"],
  ["发票抬头与申请不符", "收到的票据缺少公司全称。"],
  ["培训取消未提前通知", "到场后才得知课程取消。"],
  ["换货少发配件", "包装内没有电源线。"],
  ["实物容量与标注不符", "包装容量和选购页不同。"],
  ["远程协助多次中断", "两次预约均未完成。"],
  ["滤芯更换后仍有异味", "按手册操作后仍有异味。"],
  ["安装后墙面未清理", "现场留下包装和碎屑。"],
];
for (const [i, [title, body]] of complaints.entries()) {
  await pause(210);
  const { id } = await c.cmd("提交反馈", {
    topic: "投诉",
    project_id: projects[i % 10],
    title,
    body,
  });
  if (i === 9 || i % 3 === 2) continue;
  await h.cmd("受理", { id });
  if (i % 3 === 0) {
    await h.cmd("答复", {
      id,
      body: [
        "已安排换机，取件时间已确认。",
        "已更换外壳并寄出。",
        "已转入下期培训并保留名额。",
      ][i / 3],
    });
    if (i === 0)
      await c.cmd("评价", { id, body: "已收到替换设备。", score: 5 });
  }
}
console.log("Seed HTTP checks", checks);
for (const [i, title] of [
  "允许自选送货时段",
  "增加楼层搬运选项",
  "支持周末安装",
  "增加大字模式",
  "增加滤芯寿命提醒",
  "增加到货前电话确认",
].entries()) {
  const { id } = await c.cmd("提交反馈", {
    topic: "建议",
    project_id: projects[[2, 2, 1, 0, 0, 2][i]],
    title,
    body: [
      "希望增加晚间配送选项。",
      "大件希望提供上楼服务。",
      "工作日家中无人。",
      "希望放大面板文字。",
      "希望提前一周收到更换提醒。",
      "方便提前安排收件。",
    ][i],
  });
  if (i === 5) continue;
  await h.cmd("受理", { id });
  if (i === 2 || i === 3) {
    await h.cmd("改进", {
      id,
      improvement: "已采纳",
      body: i === 2 ? "将试行周六上午安装。" : "已列入下一版更新计划。",
    });
    await h.cmd("答复", { id, body: "感谢建议，可在这里查看后续进度。" });
    await a.cmd("致谢", { id });
  }
  await pause(250);
}
console.log("Seed total HTTP checks", checks);
