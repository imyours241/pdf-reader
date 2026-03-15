package com.example.pdfreader

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class PdfReaderApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
