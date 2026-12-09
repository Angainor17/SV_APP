package su.sv.shpargalki.presentation.tree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import su.sv.shpargalki.domain.model.DialecticsNode

class DialecticsTreeGroupingTest {

    private fun node(id: String, order: Int, subsection: String) = DialecticsNode(
        id = id,
        order = order,
        term = id,
        german = "",
        section = "bytie",
        subsection = subsection,
        popov = "",
        hegel = "",
        svremya = "",
        derivation = "",
    )

    @Test
    fun `empty list gives no groups`() {
        assertTrue(groupBySubsection(emptyList()).isEmpty())
    }

    @Test
    fun `nodes are grouped by consecutive subsection`() {
        val groups = groupBySubsection(
            listOf(node("a", 1, "A"), node("b", 2, "A"), node("c", 3, "B"))
        )

        assertEquals(listOf("A", "B"), groups.map { it.title })
        assertEquals(listOf(listOf("a", "b"), listOf("c")), groups.map { g -> g.nodes.map { it.id } })
    }

    @Test
    fun `nodes are sorted by order before grouping`() {
        val groups = groupBySubsection(
            listOf(node("c", 3, "B"), node("a", 1, "A"), node("b", 2, "A"))
        )

        assertEquals(listOf("A", "B"), groups.map { it.title })
        assertEquals(listOf("a", "b"), groups[0].nodes.map { it.id })
    }

    @Test
    fun `same subsection separated by another one yields separate groups`() {
        val groups = groupBySubsection(
            listOf(node("a", 1, "A"), node("b", 2, "B"), node("c", 3, "A"))
        )

        assertEquals(listOf("A", "B", "A"), groups.map { it.title })
    }
}
