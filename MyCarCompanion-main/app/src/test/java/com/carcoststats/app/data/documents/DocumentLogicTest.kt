package com.carcoststats.app.data.documents

import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.documents.documentKey
import com.carcoststats.app.data.documents.documentStatus
import com.carcoststats.app.data.documents.documentsNeedingAttention
import com.carcoststats.app.data.documents.safeManagedName
import com.carcoststats.app.data.documents.sortDocumentsByUrgency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DocumentLogicTest {
    private val today = LocalDate.parse("2026-11-29")
    private fun doc(title: String, expiry: String, remind: Int = 30, type: DocumentType = DocumentType.OTHER, id: Long = 0) =
        VehicleDocument(id = id, title = title, type = type, expiryDate = expiry, remindDaysBefore = remind)

    @Test fun statusIsValidWhenFarFromExpiry() {
        val s = documentStatus(doc("RC", "2027-06-01"), today)
        assertEquals(DocStatus.VALID, s.status)
        assertEquals(184L, s.daysLeft)
    }

    @Test fun statusIsExpiringSoonInsideTheReminderWindow() {
        assertEquals(DocStatus.EXPIRING_SOON, documentStatus(doc("Ins", "2026-12-20"), today).status)
        assertEquals(DocStatus.EXPIRING_SOON, documentStatus(doc("Ins", "2026-11-29"), today).status)   // expires today
    }

    @Test fun windowIsConfigurablePerDocument() {
        val d = doc("PUC", "2026-12-20", remind = 10)    // 21 days away, window 10
        assertEquals(DocStatus.VALID, documentStatus(d, today).status)
        assertEquals(DocStatus.EXPIRING_SOON, documentStatus(d.copy(remindDaysBefore = 30), today).status)
    }

    @Test fun pastExpiryIsExpired() {
        val s = documentStatus(doc("Old", "2026-11-28"), today)
        assertEquals(DocStatus.EXPIRED, s.status)
        assertEquals(-1L, s.daysLeft)
    }

    @Test fun noOrUnreadableExpiryIsNotTracked() {
        assertEquals(DocStatus.NO_EXPIRY, documentStatus(doc("Invoice", ""), today).status)
        assertEquals(DocStatus.NO_EXPIRY, documentStatus(doc("Bad", "not-a-date"), today).status)
        assertNull(documentStatus(doc("Invoice", ""), today).daysLeft)
    }

    @Test fun sortingPutsTheMostUrgentFirst() {
        val sorted = sortDocumentsByUrgency(
            listOf(
                doc("Valid", "2028-01-01", id = 1),
                doc("None", "", id = 2),
                doc("Soon", "2026-12-10", id = 3),
                doc("Expired", "2026-01-01", id = 4)
            ), today
        )
        assertEquals(listOf("Expired", "Soon", "Valid", "None"), sorted.map { it.title })
    }

    @Test fun attentionCountsExpiredAndExpiringSoon() {
        val docs = listOf(doc("a", "2026-01-01"), doc("b", "2026-12-10"), doc("c", "2030-01-01"), doc("d", ""))
        assertEquals(2, documentsNeedingAttention(docs, today))
    }

    @Test fun mergeKeyIgnoresCaseAndSpacesButNotNumbersOrExpiry() {
        val a = VehicleDocument(title = " My RC ", type = DocumentType.REGISTRATION, number = "KL01", expiryDate = "2030-01-01")
        val b = VehicleDocument(title = "my rc", type = DocumentType.REGISTRATION, number = "kl01", expiryDate = "2030-01-01")
        assertEquals(documentKey(a), documentKey(b))
        assertNotEquals(documentKey(a), documentKey(b.copy(expiryDate = "2031-01-01")))
        assertNotEquals(documentKey(a), documentKey(b.copy(type = DocumentType.INSURANCE)))
    }

    @Test fun generalDocumentsAreRecognised() {
        assertTrue(doc("Licence", "2030-01-01").copy(vehicleId = 0).isGeneral)
        assertTrue(!doc("RC", "2030-01-01").copy(vehicleId = 4).isGeneral)
        assertTrue(DocumentType.DRIVING_LICENCE.generalByDefault)
        assertTrue(!DocumentType.REGISTRATION.generalByDefault)
    }

    @Test fun storedPathsCannotEscapeTheLockerFolder() {
        assertEquals("a1.pdf", safeManagedName("documents/a1.pdf", "documents/"))
        assertNull(safeManagedName("documents/../databases/car.db", "documents/"))
        assertNull(safeManagedName("documents/sub/a.pdf", "documents/"))
        assertNull(safeManagedName("documents/", "documents/"))
        assertNull(safeManagedName("receipts/a.jpg", "documents/"))       // wrong folder
        assertNull(safeManagedName("/etc/passwd", "documents/"))
    }
}
