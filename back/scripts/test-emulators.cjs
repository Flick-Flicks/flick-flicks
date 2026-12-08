// The test project and ports are separate from the developer's running demo.
const {spawnSync} = require("node:child_process");
const fs = require("node:fs");
const path = require("node:path");
const root = path.join(__dirname, "..");
const config = JSON.parse(fs.readFileSync(path.join(root,"firebase.json"), "utf8"));
const ports = {auth:19099, firestore:18181, functions:15001, hub:14400, logging:14500, eventarc:19299, tasks:19499};
for (const [service, port] of Object.entries(ports))
  config.emulators[service] = {...config.emulators[service], host:"127.0.0.1", port};
config.emulators.firestore.websocketPort = 19150;
config.emulators.ui = {enabled:false};
const file = path.join(root, ".firebase-test-" + process.pid + ".local");
fs.writeFileSync(file, JSON.stringify(config), {flag:"wx"});
try {
  const result = spawnSync(process.execPath, [
    path.join(root,"node_modules/firebase-tools/lib/bin/firebase.js"), "emulators:exec",
    "--config", file, "--project", "demo-flick-flicks-tests", "--only", "auth,firestore,functions",
    "node --test test/integration.mjs"
  ], {cwd:root, stdio:"inherit", env:{...process.env, FLICK_TEST_PROJECT:"demo-flick-flicks-tests", FLICK_TEST_FUNCTIONS_HOST:"127.0.0.1:"+ports.functions}});
  if (result.error) throw result.error;
  process.exitCode = result.status ?? 1;
} finally { fs.unlinkSync(file); }
