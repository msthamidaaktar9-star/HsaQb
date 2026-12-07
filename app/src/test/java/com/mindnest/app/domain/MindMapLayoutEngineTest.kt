package com.mindnest.app.domain

import com.mindnest.app.data.TopicRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MindMapLayoutEngineTest {
    private fun topic(id: Long, parent: Long?, title: String, order: Int = 0) =
        TopicRecord(id, 1, parent, title, "", "#E9DDFB", order)

    @Test fun createsVisibleNodesAndParentChildLinks() {
        val records = listOf(
            topic(1, null, "Main idea"),
            topic(2, 1, "Branch A", 0),
            topic(3, 2, "Detail A1"),
            topic(4, 1, "Branch B", 1)
        )
        val layout = MindMapLayoutEngine.layout(records)
        assertEquals(4, layout.nodes.size)
        assertEquals(3, layout.links.size)
        assertTrue(layout.nodes.all { it.left >= 0f && it.top >= 0f })
        assertTrue(layout.links.any { it.parentId == 1L && it.childId == 2L })
    }

    @Test fun firstLevelBranchesAlternateSides() {
        val records = listOf(topic(1, null, "Root"), topic(2, 1, "Right", 0), topic(3, 1, "Left", 1))
        val layout = MindMapLayoutEngine.layout(records)
        assertEquals(1, layout.nodes.single { it.topic.id == 2L }.side)
        assertEquals(-1, layout.nodes.single { it.topic.id == 3L }.side)
    }

    @Test fun handlesVeryDeepTreesWithoutRecursion() {
        val records = (1L..10_000L).map { id -> topic(id, if (id == 1L) null else id - 1, "Node $id") }
        val layout = MindMapLayoutEngine.layout(records)
        assertEquals(10_000, layout.nodes.size)
        assertEquals(9_999, layout.links.size)
        assertTrue(layout.width > 2_000_000f)
    }
}
