package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.treeStructure.Tree
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath

class ModuleTreeExpandActionsTest : BasePlatformTestCase() {

    fun testExpandSelectedExpandsOnlySelectedSubtree() {
        val fixture = createTreeFixture()
        val tree = fixture.tree
        tree.selectionPath = fixture.pairAPath

        expandSelected(tree)

        assertTrue(tree.isExpanded(fixture.pairAPath))
        assertTrue(tree.isExpanded(fixture.commonMainPath))
        assertTrue(tree.isExpanded(fixture.groupPath))
        assertTrue(tree.isExpanded(fixture.commonTestPath))
        assertFalse(tree.isExpanded(fixture.pairBPath))
        assertFalse(tree.isExpanded(fixture.pairBScopePath))
    }

    fun testCollapseSelectedCollapsesOnlySelectedSubtree() {
        val fixture = createTreeFixture()
        val tree = fixture.tree
        tree.expandPath(fixture.pairAPath)
        tree.expandPath(fixture.commonMainPath)
        tree.expandPath(fixture.groupPath)
        tree.expandPath(fixture.commonTestPath)
        tree.expandPath(fixture.pairBPath)
        tree.expandPath(fixture.pairBScopePath)
        tree.selectionPath = fixture.commonMainPath

        collapseSelected(tree)

        assertFalse(tree.isExpanded(fixture.commonMainPath))
        assertFalse(tree.isExpanded(fixture.groupPath))
        assertTrue(tree.isExpanded(fixture.pairAPath))
        assertTrue(tree.isExpanded(fixture.commonTestPath))
        assertTrue(tree.isExpanded(fixture.pairBPath))
        assertTrue(tree.isExpanded(fixture.pairBScopePath))

        tree.selectionPath = fixture.pairAPath
        collapseSelected(tree)

        assertFalse(tree.isExpanded(fixture.pairAPath))
        assertFalse(tree.isExpanded(fixture.commonMainPath))
        assertTrue(tree.isExpanded(fixture.pairBPath))
    }

    private data class TreeFixture(
        val tree: Tree,
        val pairAPath: TreePath,
        val commonMainPath: TreePath,
        val groupPath: TreePath,
        val commonTestPath: TreePath,
        val pairBPath: TreePath,
        val pairBScopePath: TreePath
    )

    private fun createTreeFixture(): TreeFixture {
        val root = DefaultMutableTreeNode("root")
        val pairA = DefaultMutableTreeNode("pairA")
        val commonMain = DefaultMutableTreeNode("commonMain")
        val group = DefaultMutableTreeNode("group")
        val dep = DefaultMutableTreeNode("dep")
        val commonTest = DefaultMutableTreeNode("commonTest")
        val testGroup = DefaultMutableTreeNode("testGroup")
        val testDep = DefaultMutableTreeNode("testDep")
        pairA.add(commonMain)
        commonMain.add(group)
        group.add(dep)
        pairA.add(commonTest)
        commonTest.add(testGroup)
        testGroup.add(testDep)
        root.add(pairA)

        val pairB = DefaultMutableTreeNode("pairB")
        val pairBScope = DefaultMutableTreeNode("commonMain")
        val pairBDep = DefaultMutableTreeNode("dep")
        pairB.add(pairBScope)
        pairBScope.add(pairBDep)
        root.add(pairB)

        val tree = Tree(DefaultTreeModel(root)).apply {
            isRootVisible = false
            showsRootHandles = true
        }
        val pairAPath = TreePath(arrayOf(root, pairA))
        return TreeFixture(
            tree = tree,
            pairAPath = pairAPath,
            commonMainPath = pairAPath.pathByAddingChild(commonMain),
            groupPath = pairAPath.pathByAddingChild(commonMain).pathByAddingChild(group),
            commonTestPath = pairAPath.pathByAddingChild(commonTest),
            pairBPath = TreePath(arrayOf(root, pairB)),
            pairBScopePath = TreePath(arrayOf(root, pairB)).pathByAddingChild(pairBScope)
        )
    }
}
