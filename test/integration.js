import { client, password, checks, pause, secret } from "./client.js";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
const a = client(),
  c = client(),
  h = client(),
  other = client(),
  tech = client(),
  guest = client();
await guest.list("tickets", {}, 401);
await a.login();
await c.login("river", password, "customer");
await h.login("support", password);
await other.login("lake", password, "customer");
await tech.login("tech", password);
await guest.login("river", password, "staff", 403);
await guest.login("river", secret(), "customer", 401);
await c.call("command", { op: "提交反馈" }, 403, false);
for (const kind of ["accounts", "audit", "projects", "stats"])
  await c.list(kind, {}, 403);
await h.list("accounts", {}, 403);
const { projects, agents } = await a.call("options");
const project_id = projects.find((r) => r.name === "设备使用").id;
const agent = agents.find((r) => r.name.includes("support")).id;
const d = {
  topic: "投诉",
  project_id,
  title: "设备启动后黄灯持续闪烁",
  body: "设备启动后无法使用。",
};
const image = readFileSync("public/brand/logo.jpg").toString("base64");
await h.cmd("提交反馈", d, 403);
await c.cmd("提交反馈", { ...d, image: "PHN2Zz4=" }, 400);
await c.cmd("提交反馈", { ...d, body: " " }, 400);
await c.cmd("提交反馈", { ...d, project_id: 999 }, 400);
await c.cmd("分类", {}, 403);
await a.cmd(
  "分类",
  {
    name: "设备使用",
    handler: agent,
    quota: 2,
    days_limit: 1,
    hours_limit: 3,
    enabled: 1,
  },
  409,
);
await a.cmd("冻结", { id: agent }, 409);
const { id } = await c.cmd("提交反馈", {
  ...d,
  image,
  handler: 999,
  owner_id: 999,
});
const path = "thread/" + id;
const detail = async () => (await c.call(path)).ticket;
assert.equal((await detail()).handler, agent);
const photo = "image/" + (await h.call(path)).entries[0].id;
for (const who of [tech, other, guest]) {
  const expected = who === guest ? 401 : 403;
  await who.call(path, null, expected);
  await who.call(photo, null, expected);
}
for (const who of [a, h, c]) {
  const result = await who.call(photo);
  assert.match(result.cache, /no-store/);
  assert.equal(result.bytes[0], 255);
}
await tech.cmd("受理", { id }, 403);
await c.cmd("受理", { id }, 403);
await c.cmd("追诉", { id, body: "未受理" }, 409);
await c.cmd("补充", { id, body: "补充说明：启动后转为绿灯。", image });
await h.cmd("答复", { id, body: "答复" }, 409);
await pause(800);
const parallel = async (n, fn, success) => {
  const result = await Promise.all(Array.from({ length: n }, fn));
  assert.equal(result.filter((x) => x.http === 200).length, success);
  console.log("race", success, "/", n);
};
await parallel(3, () => h.cmd("受理", { id }, [200, 409]), 1);
await c.cmd("补充", { id, body: "绕过上限" }, 409);
await a.cmd("致谢", { id, body: "未答复", title: "未答复" }, 409);
await c.cmd("追诉", { id, body: "使用时绿灯常亮是否正常？" });
const reply = { id, body: "启动自检完成后会亮绿灯，可以正常使用。", image };
await parallel(3, () => h.cmd("答复", reply, [200, 409]), 1);
await a.cmd("致谢", { id }, 409);
await h.cmd("改进", { id, improvement: "已采纳", body: "不能用于投诉" }, 409);
await c.call("export?kind=tickets", null, 403);
assert(!(await tech.call("export?kind=tickets")).csv.includes(d.title));
assert(
  (
    await h.call("export?kind=tickets&q=" + encodeURIComponent(d.title))
  ).csv.includes(d.body),
);
await pause(1200);
await parallel(
  8,
  () => c.cmd("追诉", { id, body: "重启后是否需要等待？" }, [200, 409]),
  2,
);
assert.equal((await detail()).used_count, 3);

await h.cmd("答复", { id, body: "等待自检完成即可。" });
assert.equal((await detail()).state, "已归档");
await c.cmd("追诉", { id, body: "已归档" }, 409);
await c.cmd("评价", { id, body: "说明很清楚", score: 5 });
await c.cmd("评价", { id, body: "重复", score: 5 }, 409);
assert.equal((await c.call(path)).count, 9);
assert.equal((await tech.list("tickets", { q: d.title })).total, 0);
const notice = (await c.list("notices", { q: d.title })).rows[0];
assert.equal(notice.event_name, "已答复并归档");
await other.cmd("已读", { id: notice.id }, 403);
await c.cmd("已读", { id: notice.id });
assert.equal((await h.list("notices", { q: d.title })).total, 6);
assert((await h.list("stats")).rows.length);
assert((await a.list("audit", { state: "拒绝" })).total);
await pause(850);
await c.cmd("提交反馈", { ...d, topic: "其他" }, 400);
const newSuggestion = async (title) =>
  (await c.cmd("提交反馈", { ...d, topic: "建议", body: "=1+1", image, title }))
    .id;
const first = await newSuggestion("增加用电量显示");
const second = await newSuggestion("提供按月能耗报告");
const third = await newSuggestion("增加耗电异常提醒");
const next = agents.find((r) => r.name.includes("tech")).id;
const entry = (await h.call("thread/" + third)).entries[0].id;
await h.cmd("转派", { id: third, handler: next }, 403);
await a.cmd("转派", { id: third, handler: next });
await h.call("thread/" + third, null, 403);
await h.call("image/" + entry, null, 403);
await tech.call("image/" + entry);
assert.equal((await h.list("notices", { q: "增加耗电异常提醒" })).total, 0);
assert(
  !(await h.call("export?kind=suggestions")).csv.includes("增加耗电异常提醒"),
);
assert((await tech.call("export?kind=suggestions")).csv.includes("'=1+1"));
await h.cmd("受理", { id: first });
const pair = {
  ids: [first, second].join(","),
  body: "已记录能耗显示的需求，将在评估后同步进展。",
};
await h.cmd("批量答复", pair, 409);
assert.equal((await c.call("thread/" + first)).ticket.state, "跟进中");
await h.cmd("受理", { id: second });
await h.cmd("批量答复", { ...pair, ids: first + "," + third }, 403);
await h.cmd("批量答复", { ...pair, ids: first + "," + first }, 400);
await a.cmd("批量答复", { ...pair, ids: first + "," + id }, 400);
await other.cmd("批量答复", pair, 403);
await pause(1100);
await parallel(3, () => h.cmd("批量答复", pair, [200, 409]), 1);
await h.cmd("致谢", { id: first }, 403);
const totalThanks = async () =>
  (await other.list("thanks")).rows.reduce((n, r) => n + r.total, 0);
const before = await totalThanks();
await a.cmd("致谢", { id: first, title: "不应公开", body: "不能泄露" });
assert.equal(await totalThanks(), before + 1);
const thanks = (await other.list("thanks")).rows;
assert.deepEqual(Object.keys(thanks[0]).sort(), [
  "day",
  "id",
  "title",
  "total",
]);
assert(!/增加用电|不能泄露|不应公开|陈晓禾/.test(JSON.stringify(thanks)));
await other.call("thread/" + first, null, 403);
await a.cmd("撤下", { id: first });
assert.equal(await totalThanks(), before);
await a.cmd("致谢", { id: first });
await c.cmd("追诉", { id: first, body: "请同时提供季度对比。" });
assert.equal(await totalThanks(), before);
const improve = (improvement, status) =>
  h.cmd("改进", { id: first, improvement, body: "已记录进展" }, status);
await improve("已落实", 409);
for (const stage of ["暂缓", "已采纳", "实施中", "已落实"])
  await improve(stage);
await improve("暂缓", 409);
assert.equal((await c.call("thread/" + first)).ticket.improvement, "已落实");
await h.cmd("跟进", { id: first, body: "改进已生效。" });
await h.cmd("答复", { id: first, body: "可查看本季度用电量。" });
assert.equal(
  (await h.list("stats", { q: "设备使用" })).rows.find(
    (r) => r.topic === "建议",
  ).done,
  1,
);
await pause(800);
const uid = (await a.list("accounts", { q: "lake" })).rows[0].id;
await a.cmd("冻结", { id: uid });
await other.list("thanks", {}, 401);
await a.cmd("启用", { id: uid });
await other.list("thanks", {}, 401);
await a.list("accounts", { page: 0 }, 400);
console.log(
  "HTTP checks",
  checks,
  "private images, snapshots, routing, notices, history and roles OK",
);
