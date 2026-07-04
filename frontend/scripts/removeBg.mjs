// One-off utility: make the flat dark background of logo.png transparent.
// Flood-fills from the image edges so the circular emblem stays intact.
import Jimp from 'jimp'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const SRC = path.join(__dirname, '..', 'public', 'images', 'logo.png')
const OUT = path.join(__dirname, '..', 'public', 'images', 'logo-transparent.png')

const TOLERANCE = 70 // how close to the corner color counts as background

const img = await Jimp.read(SRC)
const { width, height, data } = img.bitmap

const idx = (x, y) => (y * width + x) * 4

// Reference background colour = average of the four corners.
const corners = [
  idx(0, 0),
  idx(width - 1, 0),
  idx(0, height - 1),
  idx(width - 1, height - 1),
]
let br = 0
let bg = 0
let bb = 0
for (const c of corners) {
  br += data[c]
  bg += data[c + 1]
  bb += data[c + 2]
}
br /= corners.length
bg /= corners.length
bb /= corners.length

const close = (i) => {
  const dr = data[i] - br
  const dg = data[i + 1] - bg
  const db = data[i + 2] - bb
  return Math.sqrt(dr * dr + dg * dg + db * db) <= TOLERANCE
}

// BFS flood fill from every edge pixel.
const visited = new Uint8Array(width * height)
const stack = []
for (let x = 0; x < width; x += 1) {
  stack.push([x, 0], [x, height - 1])
}
for (let y = 0; y < height; y += 1) {
  stack.push([0, y], [width - 1, y])
}

let cleared = 0
while (stack.length) {
  const [x, y] = stack.pop()
  if (x < 0 || y < 0 || x >= width || y >= height) continue
  const p = y * width + x
  if (visited[p]) continue
  visited[p] = 1
  const i = p * 4
  if (!close(i)) continue
  data[i + 3] = 0 // transparent
  cleared += 1
  stack.push([x + 1, y], [x - 1, y], [x, y + 1], [x, y - 1])
}

await img.writeAsync(OUT)
console.log(`Done. Cleared ${cleared} background pixels -> ${OUT}`)
