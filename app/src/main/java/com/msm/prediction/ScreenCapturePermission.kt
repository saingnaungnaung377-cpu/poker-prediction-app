
package com.msm.prediction

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager

object ScreenCapturePermission {

    const val REQUEST_CODE = 1002

    fun request(activity: Activity) {

        val manager = activity.getSystemService(
            Context.MEDIA_PROJECTION_SERVICE
        ) as MediaProjectionManager

        val captureIntent = manager.createScreenCaptureIntent()

        activity.startActivityForResult(
            captureIntent,
            REQUEST_CODE
        )
    }

    fun isPermissionResult(
        requestCode: Int,
        resultCode: Int
    ): Boolean {

        return requestCode == REQUEST_CODE &&
                resultCode == Activity.RESULT_OK
    }
}
