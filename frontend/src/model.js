export const labels = {
  tickets: "投诉处理",
  suggestions: "建议处理",
  notices: "站内通知",
  thanks: "匿名致谢",
  stats: "分类统计",
  projects: "反馈分类",
  accounts: "人员账号",
  audit: "操作日志",
};
export const roles = {
  agent: "经办人",
  customer: "顾客",
  admin: "系统管理员",
};
export const columns = {
  tickets: {
    title: "反馈单 / 编号",
    state: "状态",
    category: "分类",
    customer: "提交人",
    agent: "负责人",
    remaining: "剩余追诉",
    updated: "最后更新",
  },
  projects: {
    title: "分类名称",
    state: "状态",
    agent: "负责人",
    days_limit: "追诉天数",
    quota: "追诉次数",
    hours_limit: "催办时限（小时）",
  },
  accounts: {
    title: "姓名",
    login: "登录账号",
    kind: "角色",
    state: "状态",
    created: "创建时间",
  },
  stats: {
    title: "分类",
    topic: "类型",
    done: "已落实",
    total: "反馈单数",
    waiting: "待受理",
    pending: "跟进中",
    answered: "已答复",
    closed: "已归档",
    followups: "追诉数",
    rating: "平均评分",
  },
  thanks: { title: "致谢内容", total: "建议数", day: "日期" },
  notices: {
    title: "反馈单",
    event_name: "通知",
    state: "状态",
    created: "接收时间",
  },
  audit: {
    title: "操作账号",
    action: "动作",
    target: "对象",
    state: "结果",
    created: "时间",
  },
};
export const states = {
  tickets: ["待受理", "跟进中", "已答复", "已归档"],
  projects: ["启用", "停用"],
  accounts: ["启用", "已冻结"],
  audit: ["成功", "失败", "拒绝"],
  notices: ["未读", "已读"],
};
export const fmt = (v) =>
  String(v ?? "—").replace(/^(\d{4}-\d\d-\d\d)T([\d:]+).*$/, "$1 $2");
export const value = (r, k) =>
  k === "kind"
    ? roles[r.kind]
    : k === "remaining"
      ? r.state === "已归档"
        ? "—"
        : r.quota - r.used_count + " / " + r.quota
      : fmt(r[k]);

columns.suggestions = { ...columns.tickets, improvement: "改进阶段" };
states.suggestions = states.tickets;
