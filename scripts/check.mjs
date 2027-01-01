import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { execFileSync } from "node:child_process";

const read = path => readFileSync(path, "utf8");
execFileSync(process.execPath, ["--check", "--input-type=module"], { input: read("src/main/resources/static/live.js") });
const menu = JSON.parse(read("src/main/resources/menu.json"));
assert.equal(new Set(menu.map(x => x.id)).size, menu.length);
assert.deepEqual([...new Set(menu.map(x => x.c))].sort(), ["bistro", "dakshin", "mayuri"]);
for (const item of menu) {
  assert.ok(item.name && Number.isInteger(item.price) && item.price > 0);
  assert.ok(item.prep > 0 && typeof item.stock === "boolean");
}
for (const dir of ["customer-app", "Vendor app"]) {
  const manifest = JSON.parse(read(dir + "/manifest.json"));
  for (const icon of manifest.icons) read(dir + "/" + icon.src);
  const html = read(dir + "/" + manifest.start_url);
  const js = html.split('<script type="module">')[1].split("</script>")[0];
  assert.match(js, /const tgt=e.target.closest/);
  assert.match(js, /api\/menu/);
  assert.match(js, /subscribe\('/);
  assert.match(js, /from '\/live\.js'/);
  execFileSync(process.execPath, ["--check", "--input-type=module"], { input: js });
  execFileSync(process.execPath, ["--check", dir + "/sw.js"]);
  console.log(dir, "passed");
}
console.log(menu.length, "menu items checked");
