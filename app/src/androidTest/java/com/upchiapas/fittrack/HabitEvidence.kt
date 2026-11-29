package com.upchiapas.fittrack

import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import java.io.File

/** Full window capture also includes Compose dialogs hosted in separate windows. */
internal fun saveHabitWindowEvidence(name:String){
 check(Regex("^p03b-[a-z0-9-]+$").matches(name))
 val instrumentation=InstrumentationRegistry.getInstrumentation()
 instrumentation.waitForIdleSync()
 val automation=instrumentation.uiAutomation
 val dir=File(instrumentation.targetContext.getExternalFilesDir(null),"p03b")
 check(dir.exists() || dir.mkdirs())
 val file=File(dir,"$name.png")
 // Dialog window alpha transitions run outside the Compose test clock.
 android.os.SystemClock.sleep(400)
 val bitmap=checkNotNull(automation.takeScreenshot())
 file.outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))}
 bitmap.recycle()
 for(command in listOf("mkdir -p /data/local/tmp/fittrack-p03b-evidence","cp ${file.absolutePath} /data/local/tmp/fittrack-p03b-evidence/$name.png")){
  automation.executeShellCommand(command).use{ParcelFileDescriptor.AutoCloseInputStream(it).use{s->check(s.readBytes().isEmpty())}}
 }
}
