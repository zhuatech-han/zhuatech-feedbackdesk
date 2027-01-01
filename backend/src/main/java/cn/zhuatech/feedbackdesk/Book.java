package cn.zhuatech.feedbackdesk;

import static cn.zhuatech.feedbackdesk.Rules.*;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class Book {
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder;

  Book(JdbcTemplate db, BCryptPasswordEncoder encoder) {
    this.db = db;
    this.encoder = encoder;
  }

  User active(User u, boolean lock) {
    if (u == null
        || db.queryForList(
                "select id from account where enabled=1 and id=? and revision=?"
                    + (lock ? " for share" : ""),
                u.id(),
                u.revision())
            .isEmpty()) throw new Problem(401, "请重新登录");
    return u;
  }

  void audit(String actor, String action, String target, String result) {
    db.update(
        "insert into audit(actor,action,target,result,created) values(?,?,?,?,?)",
        actor,
        action,
        target,
        result,
        now());
  }

  void alert(int user, int id, String event) {
    db.update(
        "insert into notice(recipient,ticket_id,event_name,created) values(?,?,?,?)",
        user,
        id,
        event,
        now());
  }

  void add(int id, String actor, String action, String body, byte[] image) {
    db.update(
        "insert into entry(ticket_id,actor,action,body,picture,created) values(?,?,?,?,?,?)",
        id,
        actor,
        action,
        body,
        image,
        now());
  }

  int last() {
    return db.queryForObject("select last_insert_id()", Integer.class);
  }

  static int range(Map<String, String> d, String k, int min, int max) {
    String v = field(d, k, 4);
    if (!v.matches("[0-9]{1,4}") || Integer.parseInt(v) < min || Integer.parseInt(v) > max)
      throw new Problem("请输入 " + min + " 到 " + max + " 的整数");
    return Integer.parseInt(v);
  }

  static String body(Map<String, String> d) {
    String s = Objects.toString(d.get("body"), "").strip();
    if (s.isEmpty() || s.length() > 2000 || s.contains("\0")) throw new Problem("正文应为 1 至 2000 字");
    return s;
  }

  static int num(Map<String, Object> m, String k) {
    return ((Number) m.get(k)).intValue();
  }

  static boolean expired(LocalDateTime deadline, LocalDateTime current) {
    return deadline != null && !current.isBefore(deadline);
  }

  static boolean exhausted(int quota, int used) {
    return used >= quota;
  }

  Map<String, Object> ticket(User u, int id, boolean lock) {
    var rows =
        db.queryForList(
            "select t.*,a.label as agent,c.label as customer from ticket t join account a on t.handler=a.id join account c on t.owner_id=c.id where t.id=?"
                + (lock ? " for update of t" : ""),
            id);
    if (rows.isEmpty()) throw new Problem(404, "反馈单不存在");
    var t = rows.getFirst();
    u.require(u.admin() || u.id() == num(t, u.customer() ? "owner_id" : "handler"));
    return t;
  }

  @Transactional
  public Object command(User u, Map<String, String> d) {
    String op = field(d, "op", 16);
    active(u, !op.equals("改密"));
    int key;
    switch (op) {
      case "账号" -> {
        u.require(u.admin());
        String login = field(d, "login", 32), kind = field(d, "kind", 10);
        if (!login.matches("[a-zA-Z0-9_.-]{3,32}") || !kind.matches("agent|customer"))
          throw new Problem("请核对账号格式与角色");
        db.update(
            "insert into account(login,label,passhash,kind,created) values(?,?,?,?,?)",
            login,
            field(d, "label", 40),
            encoder.encode(password(d.get("password"))),
            kind,
            now());
        key = last();
      }
      case "冻结", "启用" -> {
        u.require(u.admin());
        key = id(d, "id");
        if (db.queryForList("select id from account where id=? and kind<>'admin' for update", key)
            .isEmpty()) throw new Problem(403, "不可更改此账号");
        if (op.equals("冻结")
            && db.queryForObject(
                        "select count(*) from project where handler=? and enabled=1",
                        Integer.class,
                        key)
                    + db.queryForObject(
                        "select count(*) from ticket where handler=? and state<>'已归档'",
                        Integer.class,
                        key)
                > 0) throw new Problem(409, "请先调整分类负责人并处理完未关闭的反馈单");
        db.update(
            "update account set enabled=?,revision=revision+1 where id=?",
            op.equals("启用") ? 1 : 0,
            key);
      }
      case "改密" -> {
        key = u.id();
        var old =
            db.queryForList(
                "select passhash from account where id=? and revision=? and enabled=1 for update",
                key,
                u.revision());
        if (old.isEmpty()
            || !encoder.matches(password(d.get("old")), old.getFirst().get("passhash").toString()))
          throw new Problem("当前密码错误");
        db.update(
            "update account set passhash=?,revision=revision+1 where id=?",
            encoder.encode(password(d.get("password"))),
            key);
      }
      case "分类" -> {
        u.require(u.admin());
        int handler = id(d, "handler"),
            days = range(d, "days_limit", 1, 365),
            quota = range(d, "quota", 0, 100),
            hours = range(d, "hours_limit", 1, 720),
            enabled = range(d, "enabled", 0, 1);
        String name = field(d, "name", 60);
        if (db.queryForList(
                "select id from account where id=? and enabled=1 and kind='agent' for share",
                handler)
            .isEmpty()) throw new Problem("请选择在岗的经办人");
        if (d.containsKey("id")) {
          key = id(d, "id");
          if (db.update(
                  "update project set name=?,handler=?,days_limit=?,quota=?,hours_limit=?,enabled=? where id=?",
                  name,
                  handler,
                  days,
                  quota,
                  hours,
                  enabled,
                  key)
              == 0) throw new Problem(404, "分类不存在");
        } else {
          db.update(
              "insert into project(name,handler,days_limit,quota,hours_limit,enabled) values(?,?,?,?,?,?)",
              name,
              handler,
              days,
              quota,
              hours,
              enabled);
          key = last();
        }
      }
      case "已读" -> {
        key = id(d, "id");
        u.require(
            db.update("update notice set seen=1 where id=? and recipient=?", key, u.id()) == 1);
      }
      case "提交反馈" -> {
        u.require(u.customer());
        var projects =
            db.queryForList(
                "select * from project where enabled=1 and id=? for share", id(d, "project_id"));
        if (projects.isEmpty()) throw new Problem("该分类未开放");
        var p = projects.getFirst();
        String topic = field(d, "topic", 2);
        if (!topic.matches("投诉|建议")) throw new Problem("请选择投诉或建议");
        var time = now();
        db.update(
            "insert into ticket(topic,improvement,owner_id,handler,project_id,category,title,state,days_limit,quota,hours_limit,due,created,updated) values(?,?,?,?,?,?,?,'待受理',?,?,?,?,?,?)",
            topic,
            topic.equals("建议") ? "待研判" : null,
            u.id(),
            p.get("handler"),
            p.get("id"),
            p.get("name"),
            field(d, "title", 90),
            p.get("days_limit"),
            p.get("quota"),
            p.get("hours_limit"),
            time.plusHours(num(p, "hours_limit")),
            time,
            time);
        key = last();
        add(key, u.label(), op, body(d), Pictures.clean(d.get("image")));
        alert(num(p, "handler"), key, "收到" + topic);
      }
      case "受理", "补充", "追诉", "答复", "评价", "致谢", "撤下", "改进", "跟进", "转派" -> {
        key = id(d, "id");
        transition(u, key, op, d);
      }
      case "批量答复" -> {
        u.require(!u.customer());
        var parts = field(d, "ids", 100).split(",", -1);
        var ids = new TreeSet<Integer>();
        for (String part : parts) ids.add(id(Map.of("id", part), "id"));
        if (ids.size() < 2 || ids.size() > 8 || ids.size() != parts.length)
          throw new Problem("请选择 2 至 8 条不同建议");
        for (int i : ids) {
          if (!ticket(u, i, true).get("topic").equals("建议")) throw new Problem("仅建议支持批量答复");
          transition(u, i, "答复", Map.of("body", body(d)));
          audit(u.login(), op, "ID " + i, "成功");
        }
        return Map.of("count", ids.size());
      }
      default -> throw new Problem("操作无效");
    }
    audit(u.login(), op, "ID " + key, "成功");
    return Map.of("id", key);
  }

  void transition(User u, int id, String op, Map<String, String> d) {
    var t = ticket(u, id, true);
    String state = t.get("state").toString();
    int owner = num(t, "owner_id"),
        handler = num(t, "handler"),
        used = num(t, "used_count"),
        quota = num(t, "quota");
    var time = now();
    var end = db.queryForObject("select deadline from ticket where id=?", LocalDateTime.class, id);
    if (op.equals("致谢") || op.equals("撤下")) {
      u.require(u.admin());
      if (!"建议".equals(t.get("topic")) || !state.matches("已答复|已归档"))
        throw new Problem(409, "仅可致谢已答复的建议");
      if (op.equals("致谢") == (t.get("published") != null)) throw new Problem(409, "致谢状态已变更");
      db.update("update ticket set published=? where id=?", op.equals("致谢") ? time : null, id);
      if (op.equals("致谢")) alert(owner, id, "已匿名致谢");
      return;
    }
    if (op.equals("改进")) {
      u.require(!u.customer());
      String stage = field(d, "improvement", 16);
      if (!"建议".equals(t.get("topic"))
          || state.equals("待受理")
          || !stage.matches("已采纳|实施中|已落实|暂缓")
          || "已落实".equals(t.get("improvement"))
          || stage.equals(t.get("improvement"))) throw new Problem(409, "请核对建议处理阶段");
      var before = t.get("improvement").toString();
      if (stage.equals("实施中") && !before.equals("已采纳")
          || stage.equals("已落实") && !before.equals("实施中")
          || stage.equals("已采纳") && !before.matches("待研判|暂缓"))
        throw new Problem(409, "请按采纳、实施、落实的顺序更新");
      db.update("update ticket set improvement=?,updated=? where id=?", stage, time, id);
      add(id, u.label(), op, stage + " · " + body(d), null);
      alert(owner, id, "改进进度更新");
      return;
    }
    if (op.equals("转派")) {
      u.require(u.admin());
      int next = id(d, "handler");
      if (state.equals("已归档") || handler == next) throw new Problem(409, "请为未归档单选择其他经办人");
      var agents =
          db.queryForList(
              "select label from account where id=? and enabled=1 and kind='agent' for share",
              next);
      if (agents.isEmpty()) throw new Problem("请选择在岗经办人");
      db.update("update ticket set handler=?,updated=?,reminded=0 where id=?", next, time, id);
      db.update("delete from notice where recipient=? and ticket_id=?", handler, id);
      add(id, u.label(), op, t.get("agent") + " → " + agents.getFirst().get("label"), null);
      alert(owner, id, "负责人变更");
      alert(next, id, "收到转派");
      return;
    }
    if (op.equals("跟进")) {
      u.require(!u.customer());
      if (!state.equals("跟进中")) throw new Problem(409, "请先受理待处理的反馈单");
      db.update("update ticket set updated=? where id=?", time, id);
      add(id, u.label(), op, body(d), Pictures.clean(d.get("image")));
      alert(owner, id, "处理进度更新");
      return;
    }
    if (op.equals("评价")) {
      u.require(u.customer());
      if (!state.matches("已答复|已归档") || t.get("score") != null)
        throw new Problem(409, "仅可评价已答复的反馈单一次");
      int score = range(d, "score", 1, 5);
      db.update("update ticket set state='已归档',score=?,updated=? where id=?", score, time, id);
      add(id, u.label(), op, score + " 分 · " + body(d), null);
      alert(handler, id, "收到评价");
      return;
    }
    if (state.equals("已归档")) throw new Problem(409, "此反馈已归档");
    if (op.equals("受理")) {
      u.require(!u.customer());
      if (!state.equals("待受理")) throw new Problem(409, "该反馈单已受理");
      db.update(
          "update ticket set state='跟进中',deadline=?,updated=? where id=?",
          time.plusDays(num(t, "days_limit")),
          time,
          id);
      add(id, u.label(), op, "", null);
      alert(owner, id, "已受理");
      return;
    }
    if (op.equals("答复")) {
      u.require(!u.customer());
      if (!state.equals("跟进中")) throw new Problem(409, "请先受理，已答复的反馈单不能重复答复");
      boolean close = expired(end, time) || exhausted(quota, used);
      db.update(
          "update ticket set state=?,due=null,updated=? where id=?",
          close ? "已归档" : "已答复",
          time,
          id);
      add(id, u.label(), op, body(d), Pictures.clean(d.get("image")));
      alert(owner, id, close ? "已答复并归档" : "收到答复");
      return;
    }
    u.require(u.customer());
    if (op.equals("补充")) {
      if (!state.equals("待受理")) throw new Problem(409, "受理后请通过追诉补充");
    } else {
      if (end == null || expired(end, time) || exhausted(quota, used))
        throw new Problem(409, "追诉尚未开始或已达上限");
      db.update(
          "update ticket set state='跟进中',used_count=used_count+1,reminded=if(due is null,0,reminded),due=coalesce(due,?),published=null where id=?",
          time.plusHours(num(t, "hours_limit")),
          id);
    }
    db.update("update ticket set updated=? where id=?", time, id);
    add(id, u.label(), op, body(d), Pictures.clean(d.get("image")));
    alert(handler, id, "顾客" + op);
  }

  @Scheduled(fixedDelay = 30000)
  @Transactional
  public void sweep() {
    var time = now();
    for (var row :
        db.queryForList(
            "select id,handler,owner_id,state from ticket where (due<=? and reminded=0) or (state='已答复' and deadline<=?) order by id limit 200 for update skip locked",
            time,
            time)) {
      int id = num(row, "id");
      if (row.get("state").equals("已答复")) {
        db.update("update ticket set state='已归档',updated=? where id=?", time, id);
        add(id, "系统", "关闭", "追诉期结束", null);
        alert(num(row, "owner_id"), id, "追诉期结束");
      } else {
        db.update("update ticket set reminded=1 where id=?", id);
        alert(num(row, "handler"), id, "超时催办");
      }
      audit("系统", row.get("state").equals("已答复") ? "自动关闭" : "超时催办", "ID " + id, "成功");
    }
  }
}
