// Firebase reads this emulator-only placeholder instead of contacting Secret Manager.
const fs = require("node:fs");
const path = require("node:path");
const filename = path.join(__dirname, "../functions/.secret.local");
try {
  fs.writeFileSync(filename, "TMDB_READ_TOKEN=fixture-only\n", { flag: "wx" });
} catch (err) {
  if (err.code !== "EEXIST") throw err;
}
