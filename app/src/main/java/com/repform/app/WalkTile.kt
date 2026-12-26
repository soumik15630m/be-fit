package com.repform.app

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService

class WalkTile:TileService(){
    override fun onClick(){
        super.onClick()
        val intent=Intent(this,MainActivity::class.java).setAction("com.repform.app.widget.cardio")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val action=PendingIntent.getActivity(this,41,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(action)
        else action.send()
    }
}
