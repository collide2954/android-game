package emberwood

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object Pathfinder {
    private const val DIAGONAL = 1.4142

    fun find(map: TileMap, sx: Int, sy: Int, tx: Int, ty: Int, maxNodes: Int = 6000): List<Pair<Int, Int>>? {
        if (!map.isWalkable(tx, ty)) return null
        if (sx == tx && sy == ty) return emptyList()
        val w = map.width
        val start = map.index(sx, sy)
        val goal = map.index(tx, ty)
        val g = HashMap<Int, Double>()
        val parent = HashMap<Int, Int>()
        val closed = HashSet<Int>()
        val open = java.util.PriorityQueue<Pair<Int, Double>>(compareBy { it.second })
        fun h(i: Int): Double {
            val dx = abs(i % w - tx).toDouble()
            val dy = abs(i / w - ty).toDouble()
            return max(dx, dy) + (DIAGONAL - 1) * min(dx, dy)
        }
        g[start] = 0.0
        open.add(start to h(start))
        var expanded = 0
        while (open.isNotEmpty()) {
            val (cur, _) = open.poll()
            if (cur in closed) continue
            if (cur == goal) {
                val path = ArrayDeque<Pair<Int, Int>>()
                var c = cur
                while (c != start) {
                    path.addFirst(c % w to c / w)
                    c = parent.getValue(c)
                }
                return path.toList()
            }
            closed += cur
            if (++expanded > maxNodes) return null
            val cx = cur % w
            val cy = cur / w
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = cx + dx
                val ny = cy + dy
                if (!map.passable(cx, cy, nx, ny)) continue
                if (dx != 0 && dy != 0 && !(map.passable(cx, cy, nx, cy) && map.passable(cx, cy, cx, ny))) continue
                val n = map.index(nx, ny)
                if (n in closed) continue
                val cost = g.getValue(cur) + if (dx != 0 && dy != 0) DIAGONAL else 1.0
                if (cost < (g[n] ?: Double.MAX_VALUE)) {
                    g[n] = cost
                    parent[n] = cur
                    open.add(n to cost + h(n))
                }
            }
        }
        return null
    }
}
