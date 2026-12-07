package com.mindnest.app.domain

import com.mindnest.app.data.TopicRecord
import java.util.ArrayDeque

/** Coordinates for an offline, two-sided mind-map canvas. Coordinates are in dp. */
data class MindMapNodePosition(
    val topic: TopicRecord,
    val depth: Int,
    val side: Int,
    val left: Float,
    val top: Float,
    val width: Float = 154f,
    val height: Float = 68f
) {
    val centerX: Float get() = left + width / 2f
    val centerY: Float get() = top + height / 2f
}

data class MindMapLink(val parentId: Long, val childId: Long, val side: Int)

data class MindMapLayout(
    val width: Float,
    val height: Float,
    val nodes: List<MindMapNodePosition>,
    val links: List<MindMapLink>
)

/**
 * A non-recursive layout engine for a readable two-sided mind map.
 * First-level branches alternate left/right; descendants remain on their branch side.
 */
object MindMapLayoutEngine {
    private const val NODE_WIDTH = 154f
    private const val NODE_HEIGHT = 68f
    private const val HORIZONTAL_GAP = 196f
    private const val VERTICAL_GAP = 108f

    fun layout(topics: List<TopicRecord>): MindMapLayout {
        if (topics.isEmpty()) return MindMapLayout(720f, 560f, emptyList(), emptyList())

        val children = topics.groupBy { it.parentId }.mapValues { (_, values) ->
            values.sortedWith(compareBy<TopicRecord> { it.sortOrder }.thenBy { it.id })
        }
        val roots = children[null].orEmpty().ifEmpty { listOf(topics.minBy { it.sortOrder }) }
        val visited = HashSet<Long>()
        val postOrder = ArrayList<TopicRecord>(topics.size)

        // Post-order traversal computes leaf counts without recursion (safe for very deep maps).
        val traversal = ArrayDeque<Pair<TopicRecord, Boolean>>()
        roots.asReversed().forEach { traversal.addLast(it to false) }
        while (traversal.isNotEmpty()) {
            val (node, expanded) = traversal.removeLast()
            if (!expanded) {
                if (!visited.add(node.id)) continue
                traversal.addLast(node to true)
                children[node.id].orEmpty().asReversed().forEach { child ->
                    if (child.id !in visited) traversal.addLast(child to false)
                }
            } else {
                postOrder += node
            }
        }
        // Include disconnected/cyclic records as independent visual roots instead of hiding data.
        topics.filter { it.id !in visited }.sortedBy { it.sortOrder }.forEach { orphan ->
            if (visited.add(orphan.id)) postOrder += orphan
        }

        val leafCount = HashMap<Long, Int>(topics.size)
        postOrder.forEach { node ->
            val childCount = children[node.id].orEmpty().sumOf { leafCount[it.id] ?: 0 }
            leafCount[node.id] = if (childCount == 0) 1 else childCount
        }

        val root = roots.first()
        val totalLeaves = (leafCount[root.id] ?: 1).coerceAtLeast(1)
        var maxDepth = 0
        val depthQueue = ArrayDeque<Pair<TopicRecord, Int>>()
        depthQueue.addLast(root to 0)
        val depthVisited = HashSet<Long>()
        while (depthQueue.isNotEmpty()) {
            val (node, depth) = depthQueue.removeFirst()
            if (!depthVisited.add(node.id)) continue
            maxDepth = maxOf(maxDepth, depth)
            children[node.id].orEmpty().forEach { depthQueue.addLast(it to depth + 1) }
        }
        val placements = ArrayList<MindMapNodePosition>(topics.size)
        val links = ArrayList<MindMapLink>(topics.size - 1)
        // Leave enough room on both sides even for deeply nested branches.
        val canvasWidth = maxOf(900f, 2f * (maxDepth * HORIZONTAL_GAP + NODE_WIDTH / 2f) + 200f)
        val canvasHeight = maxOf(650f, 200f + totalLeaves * VERTICAL_GAP)
        val centerX = canvasWidth / 2f

        val rootCenterY = 100f + (totalLeaves - 1) * VERTICAL_GAP / 2f
        placements += MindMapNodePosition(root, 0, 0, centerX - NODE_WIDTH / 2f, rootCenterY - NODE_HEIGHT / 2f)

        data class Pending(val node: TopicRecord, val depth: Int, val side: Int, val startLeaf: Int, val parentId: Long)
        val pending = ArrayDeque<Pending>()
        var cursor = 0
        children[root.id].orEmpty().forEachIndexed { index, child ->
            val count = (leafCount[child.id] ?: 1).coerceAtLeast(1)
            val side = if (index % 2 == 0) 1 else -1
            pending.addLast(Pending(child, 1, side, cursor, root.id))
            cursor += count
        }

        while (pending.isNotEmpty()) {
            val item = pending.removeFirst()
            val count = (leafCount[item.node.id] ?: 1).coerceAtLeast(1)
            val centerLeaf = item.startLeaf + (count - 1) / 2f
            val x = centerX + item.side * item.depth * HORIZONTAL_GAP - NODE_WIDTH / 2f
            val y = 100f + centerLeaf * VERTICAL_GAP - NODE_HEIGHT / 2f
            placements += MindMapNodePosition(item.node, item.depth, item.side, x, y)
            links += MindMapLink(item.parentId, item.node.id, item.side)
            var childCursor = item.startLeaf
            children[item.node.id].orEmpty().forEach { child ->
                pending.addLast(Pending(child, item.depth + 1, item.side, childCursor, item.node.id))
                childCursor += (leafCount[child.id] ?: 1).coerceAtLeast(1)
            }
        }

        // Keep extra roots visible as small independent branches below the main tree.
        val placedIds = placements.mapTo(HashSet()) { it.topic.id }
        val extraRoots = topics.filter { it.id !in placedIds }.sortedBy { it.sortOrder }
        extraRoots.forEachIndexed { index, node ->
            val y = 100f + (totalLeaves + index) * VERTICAL_GAP
            placements += MindMapNodePosition(node, 1, 1, centerX + HORIZONTAL_GAP - NODE_WIDTH / 2f, y - NODE_HEIGHT / 2f)
        }

        return MindMapLayout(
            width = canvasWidth,
            height = maxOf(canvasHeight, 220f + (totalLeaves + extraRoots.size) * VERTICAL_GAP),
            nodes = placements,
            links = links
        )
    }
}
