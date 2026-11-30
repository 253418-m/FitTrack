package com.upchiapas.fittrack

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.test.platform.app.InstrumentationRegistry

internal fun saveStepEvidence(name:String,node:SemanticsNodeInteraction) {
    val context=InstrumentationRegistry.getInstrumentation().targetContext
    val directory=java.io.File(context.getExternalFilesDir(null),"p05a").apply{mkdirs()}
    val bitmap=node.captureToImage().asAndroidBitmap()
    java.io.File(directory,"$name.png").outputStream().use {
        check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))
    }
    bitmap.recycle()
}
