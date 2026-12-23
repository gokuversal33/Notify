// Behavioral tests for ../firestore.rules against a local Firestore emulator.
// No npm packages needed: it uses the emulator's REST API with unsigned test tokens,
// which only an emulator accepts. It never talks to the real Firebase project.
//
// 1. Start the emulator with the rules loaded (v1.19.8 runs on Java 21; v1.23.0 needs Java 25):
//      java -jar cloud-firestore-emulator-v1.19.8.jar --host 127.0.0.1 --port 8080 --rules firestore.rules
// 2. node --test firestore-tests/rules.test.mjs
// Set FIRESTORE_EMULATOR_HOST to use another port.

import { beforeEach, test } from "node:test";
import assert from "node:assert/strict";

const PROJECT = "demo-groupsync";
const HOST = process.env.FIRESTORE_EMULATOR_HOST ?? "127.0.0.1:8080";
const DB = `projects/${PROJECT}/databases/(default)/documents`;
const API = `http://${HOST}/v1/${DB}`;

const CREATOR = "creator@example.com";
const ADMIN = "admin@example.com";
const MEMBER = "member@example.com";
const OTHER = "other@example.com";
const OUTSIDER = "outsider@example.com";

const b64 = (o) => Buffer.from(JSON.stringify(o)).toString("base64url");
function tokenFor(email) {
  const uid = email.split("@")[0];
  const now = Math.floor(Date.now() / 1000);
  return `${b64({ alg: "none", typ: "JWT" })}.${b64({
    iss: `https://securetoken.google.com/${PROJECT}`,
    aud: PROJECT,
    sub: uid,
    user_id: uid,
    email,
    iat: now,
    exp: now + 3600,
    firebase: { sign_in_provider: "password", identities: {} },
  })}.`;
}

const encode = (v) => {
  if (Array.isArray(v)) return { arrayValue: { values: v.map(encode) } };
  if (typeof v === "number") return { integerValue: String(v) };
  return { stringValue: v };
};
const fields = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, encode(v)]));

async function call(as, method, url, body) {
  const headers = { "Content-Type": "application/json" };
  if (as) headers.Authorization = `Bearer ${as === "owner" ? "owner" : tokenFor(as)}`;
  const res = await fetch(url, { method, headers, body: body && JSON.stringify(body) });
  return { status: res.status, body: await res.text() };
}
const get = (as, path) => call(as, "GET", `${API}/${path}`);
const del = (as, path) => call(as, "DELETE", `${API}/${path}`);
const create = (as, path, data) =>
  call(as, "PATCH", `${API}/${path}?currentDocument.exists=false`, { fields: fields(data) });
const update = (as, path, data) => {
  const mask = Object.keys(data).map((k) => `updateMask.fieldPaths=${k}`).join("&");
  return call(as, "PATCH", `${API}/${path}?${mask}&currentDocument.exists=true`, { fields: fields(data) });
};
const query = (as, collectionId, field, op, value) =>
  call(as, "POST", `${API}:runQuery`, {
    structuredQuery: {
      from: [{ collectionId }],
      where: { fieldFilter: { field: { fieldPath: field }, op, value: encode(value) } },
    },
  });

const allowed = (r) => assert.equal(r.status, 200, `expected allow, got ${r.status}: ${r.body}`);
const denied = (r) => assert.equal(r.status, 403, `expected PERMISSION_DENIED, got ${r.status}: ${r.body}`);

const GROUP = "groups/g1";
const TASK = `${GROUP}/Alarms/t1`;
const history = (actorEmail) => ({ actorEmail, action: "STATUS_CHANGED", remark: "note", timestampMillis: 1 });

beforeEach(async () => {
  const cleared = await fetch(`http://${HOST}/emulator/v1/${DB}`, { method: "DELETE" });
  assert.equal(cleared.status, 200);
  allowed(await create("owner", GROUP, {
    groupId: "g1",
    groupName: "Group 4",
    creatorEmail: CREATOR,
    adminEmails: [CREATOR, ADMIN],
    members: [CREATOR, ADMIN, MEMBER, OTHER],
    memberCount: 4,
  }));
  allowed(await create("owner", TASK, { title: "Diagram", status: "IN_PROGRESS", assignees: [MEMBER] }));
});

test("signed-out users and outsiders cannot read tasks", async () => {
  denied(await get(null, TASK));
  denied(await get(OUTSIDER, TASK));
  allowed(await get(MEMBER, TASK));
});

test("only the Creator or an Admin can create and delete tasks", async () => {
  const draft = { title: "New", status: "IN_PROGRESS", assignees: [] };
  denied(await create(MEMBER, `${GROUP}/Alarms/t2`, draft));
  allowed(await create(ADMIN, `${GROUP}/Alarms/t2`, draft));
  denied(await del(MEMBER, TASK));
  allowed(await del(CREATOR, TASK));
});

test("an assigned Member can submit for review but not complete", async () => {
  allowed(await update(MEMBER, TASK, { status: "TO_REVIEW" }));
  denied(await update(MEMBER, TASK, { status: "COMPLETED" }));
  denied(await update(MEMBER, TASK, { title: "Changed" }));
});

test("a Member who is not assigned cannot change the status", async () => {
  denied(await update(OTHER, TASK, { status: "TO_REVIEW" }));
});

test("a task with no named assignees is open to every Member", async () => {
  allowed(await update("owner", TASK, { assignees: [] }));
  allowed(await update(OTHER, TASK, { status: "TO_REVIEW" }));
});

test("a Member cannot reopen a task that was marked Completed", async () => {
  allowed(await update(CREATOR, TASK, { status: "COMPLETED" }));
  denied(await update(MEMBER, TASK, { status: "IN_PROGRESS" }));
  allowed(await update(ADMIN, TASK, { status: "IN_PROGRESS" }));
});

test("history entries carry the real author and cannot be edited", async () => {
  allowed(await create(MEMBER, `${TASK}/history/h1`, history(MEMBER)));
  denied(await create(MEMBER, `${TASK}/history/h2`, history(CREATOR)));
  denied(await update(CREATOR, `${TASK}/history/h1`, { remark: "rewritten" }));
});

test("joining adds only yourself", async () => {
  denied(await update(OUTSIDER, GROUP, {
    members: [CREATOR, ADMIN, MEMBER, OTHER, "friend@example.com"], memberCount: 5,
  }));
  allowed(await update(OUTSIDER, GROUP, {
    members: [CREATOR, ADMIN, MEMBER, OTHER, OUTSIDER], memberCount: 5,
  }));
});

test("a leaving Member cannot rewrite the Admin list", async () => {
  const left = { members: [CREATOR, ADMIN, OTHER], memberCount: 3 };
  denied(await update(MEMBER, GROUP, { ...left, adminEmails: [CREATOR, ADMIN, OTHER] }));
  allowed(await update(MEMBER, GROUP, { ...left, adminEmails: [CREATOR, ADMIN] }));
});

test("a leaving Admin removes themselves from the Admin list", async () => {
  allowed(await update(ADMIN, GROUP, {
    members: [CREATOR, MEMBER, OTHER], memberCount: 3, adminEmails: [CREATOR],
  }));
});

test("the Creator can hand the group to the earliest-joined member and leave", async () => {
  allowed(await update(CREATOR, GROUP, {
    members: [ADMIN, MEMBER, OTHER], memberCount: 3, creatorEmail: ADMIN, adminEmails: [ADMIN],
  }));
});

test("only the Creator can promote an Admin", async () => {
  denied(await update(MEMBER, GROUP, { adminEmails: [CREATOR, ADMIN, MEMBER] }));
  denied(await update(ADMIN, GROUP, { adminEmails: [CREATOR, ADMIN, MEMBER] }));
  allowed(await update(CREATOR, GROUP, { adminEmails: [CREATOR, ADMIN, MEMBER] }));
});

test("personal reminders are visible only to their owner", async () => {
  const path = "users/member/personalReminders/p1";
  allowed(await create(MEMBER, path, { title: "Private" }));
  allowed(await get(MEMBER, path));
  denied(await get(CREATOR, path));
});

test("a wrong invite code reads as missing by id, but a query by groupId is refused", async () => {
  // GroupRepositoryImpl must look groups up by document id only.
  assert.equal((await get(OUTSIDER, "groups/NOPE")).status, 404);
  denied(await query(OUTSIDER, "groups", "groupId", "EQUAL", "NOPE"));
  allowed(await query(MEMBER, "groups", "members", "ARRAY_CONTAINS", MEMBER));
});
