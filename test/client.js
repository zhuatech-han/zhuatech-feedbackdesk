import { parseEnv } from "node:util";
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";
import { randomBytes } from "node:crypto";
const file = process.env.FEEDBACK_ENV;
assert(file && file !== ".env", "Specify the disposable FEEDBACK_ENV");
export const env = parseEnv(readFileSync(file, "utf8"));
export const base = "http://127.0.0.1:" + Number(env.WEB_PORT);
export const secret = () => randomBytes(18).toString("hex");
export let checks = 0;
export function client() {
  let cookie = "";
  const call = async (
    path,
    data,
    expected = 200,
    header = true,
    retries = 3,
  ) => {
    const res = await fetch(base + "/api/" + path, {
      headers: {
        cookie,
        "Content-Type": "application/json",
        ...(header ? { "X-FeedbackDesk": "1" } : {}),
      },
      method: data ? "POST" : "GET",
      body: data ? JSON.stringify(data) : null,
    });
    if (res.status === 429 && path === "login" && retries > 0) {
      await pause(5400);
      return call(path, data, expected, header, retries - 1);
    }
    const body = res.headers.get("content-type")?.startsWith("text/csv")
      ? { csv: await res.text() }
      : res.headers.get("content-type")?.startsWith("image/")
        ? {
            bytes: Buffer.from(await res.arrayBuffer()),
            cache: res.headers.get("cache-control"),
          }
        : await res.json().catch(() => ({}));
    assert(
      [expected].flat().includes(res.status),
      path + " " + data?.op + " " + (body.message || res.status),
    );
    checks++;
    if (res.headers.has("set-cookie"))
      cookie = res.headers.get("set-cookie").split(";")[0];
    return { ...body, http: res.status };
  };
  return {
    call,
    login: (
      login = "admin",
      password = env.ADMIN_PASSWORD,
      mode = "staff",
      status,
    ) => call("login", { login, password, mode }, status),
    cmd: (op, rest = {}, status) => call("command", { op, ...rest }, status),
    list: (kind, params = {}, status) =>
      call("page?" + new URLSearchParams({ kind, ...params }), null, status),
  };
}
export const pause = (ms = 500) => new Promise((ok) => setTimeout(ok, ms));
export const password = env.ADMIN_PASSWORD.slice(0, 26);
