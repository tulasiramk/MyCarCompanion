package com.carcoststats.app.data.db.dao

import android.content.ContentValues
import android.database.sqlite.SQLiteOpenHelper
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.documents.VehicleDocument

internal class DocumentDao(private val dbProvider: SQLiteOpenHelper) {
    private fun readDocuments(sql: String, args: Array<String>): List<VehicleDocument> {
        val list = mutableListOf<VehicleDocument>()
        dbProvider.readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(
                    VehicleDocument(
                        id = c.lng("id"),
                        vehicleId = c.lng("vehicle_id"),
                        type = runCatching { DocumentType.valueOf(c.str("type")) }.getOrDefault(DocumentType.OTHER),
                        title = c.str("title"),
                        number = c.str("doc_number"),
                        issueDate = c.str("issue_date"),
                        expiryDate = c.str("expiry_date"),
                        remindDaysBefore = c.int("remind_days"),
                        notes = c.str("notes"),
                        filePath = c.str("file_path"),
                        fileName = c.str("file_name")
                    )
                )
            }
        }
        return list
    }

    fun getDocuments(vehicleId: Long): List<VehicleDocument> =
        readDocuments("SELECT * FROM ${Schema.TABLE_DOCUMENT} WHERE vehicle_id = ? ORDER BY id ASC", arrayOf(vehicleId.toString()))

    fun getAllDocuments(): List<VehicleDocument> =
        readDocuments("SELECT * FROM ${Schema.TABLE_DOCUMENT} ORDER BY id ASC", emptyArray())

    private fun documentValues(d: VehicleDocument) = ContentValues().apply {
        put("vehicle_id", d.vehicleId)
        put("type", d.type.name)
        put("title", d.title)
        put("doc_number", d.number)
        put("issue_date", d.issueDate)
        put("expiry_date", d.expiryDate)
        put("remind_days", d.remindDaysBefore)
        put("notes", d.notes)
        put("file_path", d.filePath)
        put("file_name", d.fileName)
    }

    fun insertDocument(d: VehicleDocument): Long =
        dbProvider.writableDatabase.insert(Schema.TABLE_DOCUMENT, null, documentValues(d))

    fun updateDocument(d: VehicleDocument) {
        dbProvider.writableDatabase.update(Schema.TABLE_DOCUMENT, documentValues(d), "id = ?", arrayOf(d.id.toString()))
    }

    fun deleteDocument(id: Long) {
        dbProvider.writableDatabase.delete(Schema.TABLE_DOCUMENT, "id = ?", arrayOf(id.toString()))
    }
}
