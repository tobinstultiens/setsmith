package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A folder is the same folder when its storage app identifies it the same way: the authority and the tree document
 * id of its tree URI, however the URI is spelled (DAT-02, choosing the folder again). [DocumentTreeBackupFolders]
 * compares these keys; `AutomaticBackupTest` covers that comparison end to end.
 */
@RunWith(AndroidJUnit4::class)
class ContentResolverDocumentTreeTest {
    private val tree = ContentResolverDocumentTree(ApplicationProvider.getApplicationContext())

    private val picked = "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FSetsmithTest"

    @Test
    fun `two spellings of the same tree URI have the same key`() {
        val spelledOut = "content://com.android.externalstorage.documents/tree/primary:Documents%2FSetsmithTest"
        assertEquals("com.android.externalstorage.documents/primary:Documents/SetsmithTest", tree.folderKey(picked))
        assertEquals(tree.folderKey(picked), tree.folderKey(spelledOut))
    }

    @Test
    fun `another folder or another storage app has another key`() {
        val sibling = "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FOther"
        val otherApp = "content://com.example.cloud.documents/tree/primary%3ADocuments%2FSetsmithTest"
        assertNotEquals(tree.folderKey(picked), tree.folderKey(sibling))
        assertNotEquals(tree.folderKey(picked), tree.folderKey(otherApp))
    }

    @Test
    fun `a URI that is not a tree URI has no key`() {
        assertNull(tree.folderKey("content://com.android.externalstorage.documents/document/primary%3ADocuments"))
        assertNull(tree.folderKey("not a uri"))
    }
}
