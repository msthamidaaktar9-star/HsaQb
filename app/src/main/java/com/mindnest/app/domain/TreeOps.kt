package com.mindnest.app.domain

import com.mindnest.app.data.TopicRecord
import com.mindnest.app.data.TopicRow
import java.util.ArrayDeque

/** Converts flat, parent-linked topics into a safe, depth-aware presentation order. */
object TreeOps {
    fun flatten(topics: List<TopicRecord>): List<TopicRow> {
        if (topics.isEmpty()) return emptyList()
        val children = topics.groupBy { it.parentId }
        val result = mutableListOf<TopicRow>()
        val visited = mutableSetOf<Long>()

        // Iterative depth-first traversal avoids JVM stack overflow for very deep user-created maps.
        fun visitSeeds(seeds: List<TopicRecord>, initialDepth: Int) {
            val stack = ArrayDeque<Pair<TopicRecord, Int>>()
            seeds.asReversed().forEach { stack.addLast(it to initialDepth) }
            while (stack.isNotEmpty()) {
                val (topic, depth) = stack.removeLast()
                if (!visited.add(topic.id)) continue
                result += TopicRow(topic, depth.coerceAtMost(32))
                val orderedChildren = children[topic.id].orEmpty()
                    .sortedWith(compareBy<TopicRecord> { it.sortOrder }.thenBy { it.id })
                orderedChildren.asReversed().forEach { stack.addLast(it to depth + 1) }
            }
        }

        val roots = children[null].orEmpty()
            .sortedWith(compareBy<TopicRecord> { it.sortOrder }.thenBy { it.id })
        visitSeeds(roots, 0)

        // Orphans and cycles are still shown rather than silently disappearing.
        topics.filter { it.id !in visited }
            .sortedWith(compareBy<TopicRecord> { it.sortOrder }.thenBy { it.id })
            .forEach { if (it.id !in visited) visitSeeds(listOf(it), 0) }
        return result
    }

    fun siblingParentId(selected: TopicRecord?): Long? = selected?.parentId
}
