package com.example.pdfreader.service

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

class PdfTextExtractor(private val context: Context) {

    fun extractText(uri: Uri): String {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("PDF 파일을 열 수 없습니다.")

        return inputStream.use { stream ->
            val document = PDDocument.load(stream)
            document.use { doc ->
                val stripper = PDFTextStripper()
                stripper.getText(doc)
            }
        }
    }
}
