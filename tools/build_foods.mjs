// 식약처 전국통합식품영양성분정보로 assets/foods.csv 를 다시 만든다.
// 사용법: node tools/build_foods.mjs <음식.json> <원재료성.json> <가공식품.json> <기존 foods.csv> <새 foods.csv> [대조표.csv]
// foods_map.txt 에 없는 음식은 기존 값을 두고 출처를 "추정"으로 적는다.
// 자료(공공데이터포털): 음식 15100070, 원재료성 식품 15100065, 가공식품 15100066
import fs from 'fs';
import path from 'path';

const [D, R, P] = process.argv.slice(2, 5).map(p => JSON.parse(fs.readFileSync(p, 'utf8')));
const [oldCsv, newCsv, report] = process.argv.slice(5);
const KEYS = ['ENERC', 'CHOCDF', 'PROT', 'FATCE'];
const norm = s => s.replace(/\s/g, '');
const vals = r => KEYS.map(k => Number(r[k]));
const complete = r => KEYS.every(k => r[k] !== '' && r[k] != null && Number.isFinite(Number(r[k])));
// 제품 정보에는 잘못 적힌 값이 섞여 있어, 탄단지로 계산한 칼로리와 15% 넘게 다르면 쓰지 않는다.
const consistent = r => {
  const [k, c, p, f] = vals(r);
  return k > 0 && Math.abs(4 * c + 4 * p + 9 * f - k) <= k * 0.15;
};
const mean = list => KEYS.map((_, i) => list.reduce((s, v) => s + v[i], 0) / list.length);

function pick(kind, sel) {
  if (kind[0] === 'D') {
    const from = kind.slice(1).match(/../g);
    const generic = D.filter(r => r.REST_NM === '해당없음' && complete(r)
      && from.includes(r.FOOD_ORIGIN_NM[0] + r.DATA_PROD_NM[0]));
    // 여러 음식의 평균은 음식별 평균을 먼저 낸 뒤 구한다.
    const groups = sel.split(';').map(n => {
      const g = generic.filter(r => r.FOOD_CD === n || norm(r.FOOD_NM) === norm(n));
      if (!g.length) console.log('식품명 없음:', n, kind);
      return g;
    }).filter(g => g.length);
    if (!groups.length) return null;
    return { v: mean(groups.map(g => mean(g.map(vals)))), rows: groups.flat(), src: '식약처' };
  }
  const re = new RegExp(sel);
  if (kind === 'R') {
    const rows = R.filter(r => complete(r) && re.test(r.FOOD_NM));
    return rows.length ? { v: mean(rows.map(vals)), rows, src: '식약처' } : null;
  }
  const seen = new Set();
  const rows = (kind === 'P' ? P : D.filter(r => r.REST_NM !== '해당없음'))
    .filter(r => complete(r) && consistent(r) && re.test(norm(r.FOOD_NM)))
    .filter(r => {
      const k = norm(r.FOOD_NM) + vals(r);
      return !seen.has(k) && seen.add(k);
    })
    .sort((a, b) => a.ENERC - b.ENERC);
  if (rows.length < 3) return null;
  const cut = Math.floor(rows.length / 4); // 칼로리가 가운데인 절반만 평균
  return { v: mean(rows.slice(cut, rows.length - cut).map(vals)), rows, src: '식약처 제품평균' };
}

const map = new Map();
for (const line of fs.readFileSync(path.join(import.meta.dirname, 'foods_map.txt'), 'utf8').split(/\r?\n/)) {
  if (!line || line[0] === '#') continue;
  const p = line.split('|');
  const sv = p.length > 3 && /^\d.*\(.*\d(g|ml)\)$/.test(p.at(-1)) ? p.pop() : null;
  map.set(p[0], { kind: p[1], sel: p.slice(2).join('|'), sv });
}

const r1 = x => Math.round(x * 10) / 10;
const q = s => `"${String(s).replaceAll('"', '""')}"`;
const lines = fs.readFileSync(oldCsv, 'utf8').split(/\r?\n/).filter(Boolean);
const out = ['name,labels,serving,kcal,carb,protein,fat,source'];
const rep = ['음식,1회 분량,이전 kcal,새 kcal,출처,자료 수,근거 식품코드(최대 5개),근거 식품명(최대 5개)'];
const stat = {};
for (const line of lines.slice(1)) {
  const [name, labels, sv0, ...rest] = line.split(',');
  const m = map.get(name);
  map.delete(name);
  const got = m && pick(m.kind, m.sel);
  if (m && !got) console.log('자료 부족:', name, m.sel);
  let sv = sv0, n = rest.slice(0, 4), src = '추정';
  if (got) {
    sv = m.sv ?? sv0;
    const g = Number(sv.match(/([\d.]+)(g|ml)\)/)[1]);
    n = got.v.map((x, i) => i === 0 ? Math.round(x * g / 100) : r1(x * g / 100));
    src = got.src;
    const [k, c, p, f] = n, e = 4 * c + 4 * p + 9 * f;
    if (Math.abs(e - k) > k * 0.12 + 8) console.log('탄단지 불일치:', name, n.join('/'), Math.round(e));
  }
  stat[src] = (stat[src] || 0) + 1;
  out.push([name, labels, sv, ...n, src].join(','));
  const top = (got?.rows ?? []).slice(0, 5);
  rep.push([q(name), q(sv), rest[0], n[0], src, got?.rows.length ?? 0,
    q(top.map(r => r.FOOD_CD).join('; ')), q(top.map(r => r.FOOD_NM).join('; '))].join(','));
}
if (map.size) console.log('목록에 없는 이름:', [...map.keys()].join(', '));
fs.writeFileSync(newCsv, out.join('\n') + '\n');
if (report) fs.writeFileSync(report, '\ufeff' + rep.join('\n') + '\n');
console.log(stat);
