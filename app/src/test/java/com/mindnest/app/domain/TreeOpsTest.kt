package com.mindnest.app.domain

import com.mindnest.app.data.TopicRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class TreeOpsTest {
    @Test fun flattenKeepsParentBeforeChildrenAndComputesDepth() {
        val rows = TreeOps.flatten(listOf(
            TopicRecord(3, 1, 2, "Grandchild", "", "#ffffff", 0),
            TopicRecord(2, 1, 1, "Child", "", "#ffffff", 0),
            TopicRecord(1, 1, null, "Root", "", "#ffffff", 0)
        ))
        assertEquals(listOf("Root", "Child", "Grandchild"), rows.map { it.topic.title })
        assertEquals(listOf(0, 1, 2), rows.map { it.depth })
    }

    @Test fun flattenDoesNotDropOrphansOrLoopForeverOnCycles() {
        val rows = TreeOps.flatten(listOf(
            TopicRecord(10, 1, 99, "Orphan", "", "#ffffff", 0),
            TopicRecord(11, 1, 12, "Cycle A", "", "#ffffff", 1),
            TopicRecord(12, 1, 11, "Cycle B", "", "#ffffff", 2)
        ))
        assertEquals(setOf(10L, 11L, 12L), rows.map { it.topic.id }.toSet())
    }
    @Test fun flattenHandlesVeryDeepTreesWithoutRecursiveStackGrowth() {
        val topics = (1L..10_000L).map { id ->
            TopicRecord(id, 1, if (id == 1L) null else id - 1, "Node $id", "", "#ffffff", 0)
        }
        val rows = TreeOps.flatten(topics)
        assertEquals(10_000, rows.size)
        assertEquals(32, rows.last().depth)
    }

}
