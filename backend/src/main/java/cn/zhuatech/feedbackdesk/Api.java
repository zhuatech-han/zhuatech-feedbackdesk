package cn.zhuatech.feedbackdesk;

import static cn.zhuatech.feedbackdesk.Rules.*;

import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import org.springframework.dao.*;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Api {
  final Book book;
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder;
  final String dummy;

  Api(Book book, JdbcTemplate db, BCryptPasswordEncoder encoder) {
    this.book = book;
    this.db = db;
    this.encoder = encoder;
    dummy = encoder.encode(UUID.randomUUID().toString());
  }

  User current(HttpServletRequest r) {
    var session = r.getSession(false);
    User u = book.active(session == null ? null : (User) session.getAttribute("user"), false);
    String expected = r.getHeader("X-Account");
    if (expected != null && !expected.equals(u.login())) throw new Problem(401, "登录账号已切换");
    return u;
  }

  void header(String h) {
    if (!"1".equals(h)) throw new Problem(403, "无效请求");
  }

  @PostMapping("/login")
  Object login(
      HttpServletRequest r,
      @RequestHeader(value = "X-FeedbackDesk", defaultValue = "") String h,
      @RequestBody Map<String, String> data) {
    header(h);
    String login = field(data, "login", 32), pass = field(data, "password", 72);
    if (data.get("password").getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
      throw new Problem("密码长度超限");
    var users =
        db.queryForList(
            "select id,login,label,passhash,kind,revision from account where login=? and enabled=1",
            login);
    boolean valid =
        encoder.matches(
            data.get("password"),
            users.isEmpty() ? dummy : users.getFirst().get("passhash").toString());
    if (!valid || users.isEmpty() || pass.isEmpty()) {
      book.audit("访客", "登录", "账号或密码错误", "失败");
      throw new Problem(401, "账号或密码错误");
    }
    var a = users.getFirst();
    var u =
        new User(
            (int) a.get("id"),
            (String) a.get("login"),
            (String) a.get("label"),
            (String) a.get("kind"),
            (int) a.get("revision"));
    if (u.customer() != "customer".equals(data.get("mode"))) throw new Problem(403, "请使用对应的登录入口");
    if (r.getSession(false) != null) r.getSession().invalidate();
    r.getSession(true).setAttribute("user", u);
    book.audit(u.login(), "登录", u.kind(), "成功");
    return u;
  }

  @PostMapping("/logout")
  Object logout(
      HttpServletRequest r, @RequestHeader(value = "X-FeedbackDesk", defaultValue = "") String h) {
    header(h);
    if (r.getSession(false) != null) r.getSession().invalidate();
    return Map.of("ok", true);
  }

  @GetMapping("/session")
  Object session(HttpServletRequest r) {
    var u = current(r);
    return Map.of("user", u);
  }

  @PostMapping("/command")
  Object command(
      HttpServletRequest r,
      @RequestHeader(value = "X-FeedbackDesk", defaultValue = "") String h,
      @RequestBody Map<String, String> data) {
    header(h);
    var u = current(r);
    try {
      Object answer = book.command(u, data);
      if ("改密".equals(data.get("op"))) r.getSession().invalidate();
      return answer;
    } catch (Problem | DataAccessException e) {
      String op = Objects.toString(data.get("op"), "");
      book.audit(
          u.login(),
          op.matches("转派|跟进|改进|致谢|撤下|批量答复|提交反馈|补充|追诉|受理|答复|评价|冻结|改密|分类|账号|已读") ? op : "请求",
          Objects.toString(data.get("id"), "").matches("[0-9]{1,9}") ? "ID " + data.get("id") : "—",
          e instanceof Problem p && p.status == 403 ? "拒绝" : "失败");
      throw e;
    }
  }

  @ExceptionHandler(Problem.class)
  ResponseEntity<?> problem(Problem p) {
    return ResponseEntity.status(p.status).body(Map.of("message", p.getMessage()));
  }

  @ExceptionHandler(DuplicateKeyException.class)
  ResponseEntity<?> duplicate() {
    return ResponseEntity.status(409).body(Map.of("message", "账号、名称或记录重复，请刷新核对"));
  }

  @ExceptionHandler(DataAccessException.class)
  ResponseEntity<?> unavailable() {
    return ResponseEntity.status(503).body(Map.of("message", "数据库繁忙，请刷新核对后重试"));
  }

  @GetMapping("/options")
  Object options(HttpServletRequest r) {
    var u = current(r);
    var rows =
        db.queryForList(
            "select id,name,days_limit,quota from project where enabled=1 order by name");
    return Map.of(
        "projects",
        rows,
        "agents",
        u.admin()
            ? db.queryForList(
                "select id,concat(label,' · ',login) as name from account where kind='agent' and enabled=1 order by label")
            : List.of());
  }

  @GetMapping("/unread")
  Object unread(HttpServletRequest r) {
    return Map.of(
        "count",
        db.queryForObject(
            "select count(*) from notice where recipient=? and seen=0",
            Integer.class,
            current(r).id()));
  }

  @GetMapping("/page")
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Object page(
      HttpServletRequest r,
      @RequestParam String kind,
      @RequestParam(defaultValue = "1") int page,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "") String state) {
    User u = current(r);
    if (page < 1 || page > 100000 || q.length() > 90 || state.length() > 20)
      throw new Problem("查询条件无效");
    String own =
        u.admin() ? "" : (" where t." + (u.customer() ? "owner_id" : "handler") + "=" + u.id());
    String source =
        switch (kind) {
          case "tickets", "suggestions" ->
              "select t.id,t.topic,t.improvement,t.title,t.category,t.state,a.label as agent,c.label as customer,t.used_count,t.quota,t.created,t.updated,t.due,t.reminded,t.published from ticket t join account a on t.handler=a.id join account c on t.owner_id=c.id"
                  + own
                  + (own.isEmpty() ? " where " : " and ")
                  + "t.topic='"
                  + (kind.equals("tickets") ? "投诉" : "建议")
                  + "'";
          case "thanks" ->
              "select date_format(published,'%Y%m%d') as id,'感谢顾客为服务改进提出建议' as title,count(*) as total,date(published) as day from ticket where topic='建议' and published is not null group by date(published),date_format(published,'%Y%m%d')";
          case "notices" ->
              "select n.id,n.ticket_id,t.title,n.event_name,if(n.seen=1,'已读','未读') as state,n.created from notice n join ticket t on n.ticket_id=t.id where n.recipient="
                  + u.id();
          case "stats" -> {
            u.require(!u.customer());
            yield "select min(t.id) as id,topic,category as title,sum(if(improvement='已落实',1,0)) as done,count(*) as total,sum(state='待受理') as waiting,sum(state='跟进中') as pending,sum(state='已答复') as answered,sum(state='已归档') as closed,sum(used_count) as followups,round(avg(score),1) as rating from ticket t"
                + own
                + " group by topic,category";
          }
          case "projects" -> {
            u.require(u.admin());
            yield "select p.*,p.name as title,a.label as agent,if(p.enabled=1,'启用','停用') as state from project p join account a on p.handler=a.id";
          }
          case "accounts" -> {
            u.require(u.admin());
            yield "select id,login,label as title,kind,created,if(enabled=1,'启用','已冻结') as state from account";
          }
          case "audit" -> {
            u.require(u.admin());
            yield "select id,actor as title,action,target,result as state,created from audit";
          }
          default -> throw new Problem("列表不存在");
        };
    String search =
        switch (kind) {
          case "tickets", "suggestions" -> "concat_ws(' ',title,category,agent,customer,id)";
          case "thanks" -> "title";
          case "audit" -> "concat_ws(' ',title,action,target)";
          case "accounts" -> "concat_ws(' ',login,title)";
          default -> "title";
        };
    String from = " from (" + source + ") records_view where locate(?," + search + ")>0";
    List<Object> args = new ArrayList<>();
    args.add(q.strip());
    if (!state.isEmpty() && !kind.matches("thanks|stats")) {
      from += " and state=?";
      args.add(state);
    }
    int total = db.queryForObject("select count(*)" + from, Integer.class, args.toArray());
    String order =
        kind.matches("tickets|suggestions")
            ? "updated desc,"
            : kind.equals("thanks") ? "day desc," : "";
    var rows =
        db.queryForList(
            "select *" + from + " order by " + order + "id desc limit 8 offset " + ((page - 1) * 8),
            args.toArray());
    return Map.of("total", total, "rows", rows);
  }

  @GetMapping("/thread/{id}")
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Object thread(
      HttpServletRequest r, @PathVariable int id, @RequestParam(defaultValue = "1") int page) {
    if (page < 1 || page > 100000) throw new Problem("页码错误");
    var u = current(r);
    var t = book.ticket(u, id, false);
    int count =
        db.queryForObject("select count(*) from entry where ticket_id=?", Integer.class, id);
    return Map.of(
        "ticket",
        t,
        "count",
        count,
        "time",
        now(),
        "entries",
        db.queryForList(
            "select id,actor,action,body,if(picture is null,0,1) as image,created from entry where ticket_id=? order by id desc limit 12 offset "
                + ((page - 1) * 12),
            id));
  }

  @GetMapping("/export")
  @Transactional
  public ResponseEntity<byte[]> export(
      HttpServletRequest r,
      @RequestParam String kind,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "") String state) {
    User u = current(r);
    u.require(!u.customer());
    if (!kind.matches("tickets|suggestions") || q.length() > 90 || state.length() > 20)
      throw new Problem("导出条件有误");
    String topic = kind.equals("tickets") ? "投诉" : "建议";
    var out = new StringBuilder("\uFEFF编号,类型,标题,分类,状态,提交人,负责人,改进,评分,动作,操作人,时间,内容,有图\r\n");
    var rows =
        db.queryForList(
            "select t.id,t.topic,t.title,t.category,t.state,c.label as customer,a.label as agent,t.improvement,t.score,e.action,e.actor,e.created,e.body,if(e.picture is null,'否','是') as attachment from ticket t join account a on a.id=t.handler join account c on c.id=t.owner_id join entry e on e.ticket_id=t.id where t.topic=? and (?=0 or t.handler=?) and (?='' or t.state=?) and locate(?,concat_ws(' ',t.title,t.category,a.label,c.label,t.id))>0 order by t.id,e.id limit 10001",
            topic,
            u.admin() ? 0 : u.id(),
            u.id(),
            state,
            state,
            q.strip());
    if (rows.size() > 10000) throw new Problem("超过一万条明细，请缩小筛选范围");
    for (var row : rows)
      out.append(String.join(",", row.values().stream().map(Api::csv).toList())).append("\r\n");
    book.audit(u.login(), "导出", topic + " " + rows.size() + " 行", "成功");
    return ResponseEntity.ok()
        .header("Content-Type", "text/csv;charset=utf-8")
        .header("Content-Disposition", "attachment; filename=feedback.csv")
        .body(out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }

  static String csv(Object v) {
    String s = Objects.toString(v, "");
    if (s.stripLeading().matches("(?s)[=+@－＝＋＠-].*")
        || s.startsWith("\t")
        || s.startsWith("\r")
        || s.startsWith("\n")) s = "'" + s;
    return "\"" + s.replace("\"", "\"\"") + "\"";
  }

  @GetMapping("/image/{id}")
  ResponseEntity<byte[]> image(HttpServletRequest r, @PathVariable int id) {
    var u = current(r);
    var rows =
        db.queryForList("select ticket_id from entry where id=? and picture is not null", id);
    if (rows.isEmpty()) throw new Problem(404, "图片不存在");
    book.ticket(u, Book.num(rows.getFirst(), "ticket_id"), false);
    return ResponseEntity.ok()
        .header("Cache-Control", "private, no-store")
        .header("Content-Type", "image/jpeg")
        .body(db.queryForObject("select picture from entry where id=?", byte[].class, id));
  }
}
