import { test } from "node:test";
import assert from "node:assert/strict";
import { once } from "node:events";

test("Wish chat HTTP contract (mock OpenAI)", async (t) => {
  process.env.OPENAI_API_KEY = "test-only";
  process.env.APP_ACCESS_TOKEN = "local-test-token-not-production-123456";
  const { app } = await import("./server.js");
  const server = app.listen(0, "127.0.0.1");
  await once(server, "listening");
  const nativeFetch = globalThis.fetch;
  const url = "http://127.0.0.1:" + server.address().port;
  let upstreamCalls = 0;
  let response = { reply: "Сайн байна уу", proposal: { title: "Шинэ хүсэл", actionSteps: ["Нэг алхам"], unexpected: true } };
  let upstreamStatus = 200;
  globalThis.fetch = async (target, options) => {
    assert.equal(target, "https://api.openai.com/v1/chat/completions");
    upstreamCalls++;
    assert.equal(options.headers.Authorization, "Bearer test-only");
    assert.equal(JSON.parse(options.body).messages.at(-1).role, "user");
    return { ok: upstreamStatus === 200, json: async () => ({ choices: [{ message: { content: JSON.stringify(response) } }] }) };
  };
  t.after(async () => { globalThis.fetch = nativeFetch; await new Promise(resolve => server.close(resolve)); });
  const ask = (messages, token = process.env.APP_ACCESS_TOKEN) => nativeFetch(url + "/v1/wishes/chat", {method:"POST", headers:{"Content-Type":"application/json", Authorization:"Bearer " + token}, body:JSON.stringify({messages})});
  const valid = [{role:"user", content:"Зорилгоо төлөвлөе"}];
  await t.test("invalid token rejected without upstream call", async () => {
    assert.equal((await ask(valid, "wrong")).status, 401); assert.equal(upstreamCalls, 0);
  });
  await t.test("invalid roles and last message rejected", async () => {
    assert.equal((await ask([{role:"system",content:"bad"}])).status, 400);
    assert.equal((await ask([{role:"assistant",content:"bad"}])).status, 400);
    assert.equal(upstreamCalls, 0);
  });
  await t.test("valid answer and allowed proposal fields", async () => {
    const r = await ask(valid); assert.equal(r.status, 200);
    assert.deepEqual(await r.json(), {reply:"Сайн байна уу",proposal:{title:"Шинэ хүсэл",actionSteps:["Нэг алхам"]}});
  });
  await t.test("invalid proposal dropped, valid reply retained", async () => {
    response = {reply:"Зөвлөгөө",proposal:{title:42,actionSteps:[""]}};
    const r=await ask(valid); assert.equal(r.status,200); assert.deepEqual(await r.json(),{reply:"Зөвлөгөө",proposal:null});
  });
  await t.test("empty AI reply rejected", async () => {
    response={reply:" "}; assert.equal((await ask(valid)).status,502);
  });
  await t.test("upstream failure reported", async () => {
    upstreamStatus=503; assert.equal((await ask(valid)).status,502);
  });
  await t.test("authenticated status does not consume an OpenAI request", async () => {
    const before = upstreamCalls;
    const r = await nativeFetch(url + "/v1/wishes/status", {headers:{Authorization:"Bearer " + process.env.APP_ACCESS_TOKEN}});
    assert.equal(r.status,200);
    assert.deepEqual(await r.json(),{ok:true,service:"husliin-sambar-wish-chat",apiConfigured:true});
    assert.equal(upstreamCalls,before);
  });
  await t.test("status rejects unauthorized requests", async () => {
    const before = upstreamCalls;
    const r = await nativeFetch(url + "/v1/wishes/status", {headers:{Authorization:"Bearer wrong","X-Forwarded-For":"192.0.2.10"}});
    assert.equal(r.status,401);
    assert.equal(upstreamCalls,before);
  });
});
