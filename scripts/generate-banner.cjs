// Generate the README banner on a pixel grid, with a serif wordmark.
const fs = require("fs");
const path = require("path");
const W = 300, H = 80;
const pixels = Array.from({ length: H }, () => Array(W).fill("#f5eddf"));
function rect(x, y, w, h, color) {
  for (let yy = Math.max(0, y); yy < Math.min(H, y + h); yy++)
    for (let xx = Math.max(0, x); xx < Math.min(W, x + w); xx++)
      pixels[yy][xx] = color;
}
const blue = ["#35346e", "#6664ad", "#9996d4", "#49468d"];
const red = ["#a13d32", "#df604a", "#ff9c83", "#b74736"];
function chain(cx, cy, angle, centers, half, radius, thickness, palettes) {
  const a = angle * Math.PI / 180, c = Math.cos(a), s = Math.sin(a);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const u = (x - cx) * c + (y - cy) * s;
    const v = -(x - cx) * s + (y - cy) * c;
    const hits = [];
    centers.forEach((center, i) => {
      const d = Math.hypot(Math.max(Math.abs(u - center) - half, 0), v) - radius;
      if (Math.abs(d) <= thickness) hits.push([i, d]);
    });
    if (!hits.length) continue;
    const [i, d] = v > 0 ? hits[0] : hits[hits.length - 1];
    const [edge, base, light, dark] = palettes[i % palettes.length];
    pixels[y][x] = Math.abs(d) > thickness - 1 ? edge :
      v < -radius * .65 && d > -.8 ? light :
      v > radius * .65 && d < 0 ? dark : base;
  }
}
function card(cx, cy, angle, accent) {
  const a = angle * Math.PI / 180, c = Math.cos(a), s = Math.sin(a);
  for (let y = 0; y < H; y++) for (let x = 130; x < W; x++) {
    const u = (x - cx) * c + (y - cy) * s;
    const v = -(x - cx) * s + (y - cy) * c;
    if (u >= -13 && u <= 15 && v >= -15 && v <= 17)
      pixels[y][x] = "#ddcfb8";
    if (u < -14 || u > 13 || v < -16 || v > 15) continue;
    const edge = u < -13 || u > 12 || v < -15 || v > 14;
    let color = edge ? "#cabb9f" : "#fff9ec";
    if (u > -10 && u < -3 && v > -11 && v < -4) color = accent;
    if (u > -10 && u < 9 && ((v >= 0 && v < 2) || (v >= 5 && v < 6)))
      color = "#b6a995";
    if (u > -9 && u < 3 && v >= 9 && v < 10) color = "#d6c9b3";
    // A small red pushpin at the top of each note.
    if (Math.hypot(u, v + 15) < 2.2) color = "#a83e32";
    if (Math.hypot(u + .5, v + 15.5) < 1.3) color = "#ed7057";
    pixels[y][x] = color;
  }
}
for (let y = 3; y < H; y += 4)
  for (let x = 3; x < W; x += 4)
    rect(x, y, 1, 1, "#e3d7c2");
rect(12, 57, 14, 1, "#d94b3a");
card(162, 42, -7, "#7772bc");
card(210, 39, 5, "#e28b65");
card(263, 37, -5, "#71a89a");
function stringBetween(x1, y1, x2, y2) {
  for (let step = 0; step <= 120; step++) {
    const t = step / 120;
    const x = Math.round(x1 + (x2 - x1) * t);
    const y = Math.round(y1 + (y2 - y1) * t + 5 * Math.sin(Math.PI * t));
    rect(x, y, 1, 1, "#c95440");
  }
}
stringBetween(160, 27, 211, 24);
stringBetween(211, 24, 262, 22);
function pushpin(cx, cy) {
  for (let y = cy - 3; y <= cy + 3; y++) for (let x = cx - 3; x <= cx + 3; x++) {
    const d = Math.hypot(x - cx, y - cy);
    if (d <= 2.8) rect(x, y, 1, 1, d > 1.8 ? "#a83e32" : y < cy ? "#ff997d" : "#df604a");
  }
}
pushpin(160, 27);
pushpin(211, 24);
pushpin(262, 22);
chain(231, 42, -17, [-36, 0, 36], 13, 10, 4.1, [Array(4).fill("#ddcfb8")]);
chain(229, 39, -17, [-36, 0, 36], 13, 10, 3.5, [blue, red, blue]);

const colors = new Map();
pixels.forEach((row, y) => {
  for (let x = 0; x < W;) {
    let end = x + 1;
    while (end < W && row[end] === row[x]) end++;
    if (!colors.has(row[x])) colors.set(row[x], []);
    colors.get(row[x]).push(`M${x} ${y}h${end-x}v1H${x}z`);
    x = end;
  }
});
const shapes = [...colors].map(([color, parts]) =>
  `<path fill="${color}" d="${parts.join("")}"/>`).join("\n");
const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="320" viewBox="0 0 300 80" role="img" aria-label="ChainLock pixel art banner">
<title>ChainLock</title>
<desc>ChainLock logo and interlocking pixel art chain in indigo and coral.</desc>
<g shape-rendering="crispEdges">${shapes}</g>
<g transform="translate(12 6) rotate(-42 5 5)" fill="none" stroke-width="1.1" stroke-linecap="round">
  <rect x="0" y="3.1" width="6.5" height="3.8" rx="1.9" stroke="#3d3a8c"/>
  <rect x="3.5" y="3.1" width="6.5" height="3.8" rx="1.9" stroke="#d94b3a"/>
</g>
<text x="12" y="37" fill="#24212c" font-family="Georgia, 'Times New Roman', serif" font-size="17" font-weight="bold">ChainLock</text>
<text x="12" y="49" fill="#514956" font-family="Arial, Helvetica, sans-serif" font-size="5.5">Digital evidence. Traceable custody.</text>
<text x="12" y="69" fill="#6b6272" font-family="Consolas, 'Courier New', monospace" font-size="4" letter-spacing=".25">FORENSIC WORKSPACE</text>
</svg>
`;
fs.writeFileSync(path.join(__dirname, "..", "docs", "chainlock-banner.svg"), svg);
