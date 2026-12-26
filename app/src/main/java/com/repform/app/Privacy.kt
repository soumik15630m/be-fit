package com.repform.app

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

internal fun MainActivity.systemSettings(){
    runCatching {startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}
        .onFailure {msg("Open Android settings, Apps, Repform.")}
}
internal fun MainActivity.permissionHelp(reason:String)=open("Permission not granted"){
    Note(reason)
    Wide("Open app settings","Settings"){systemSettings()}
    Link("Continue without access"){back()}
}

internal fun MainActivity.privacy()=open("Privacy & permissions"){
    ShieldOptions()
    Note("On this device · Your profile, workouts, routines, timers, measurements, meals, photos, notes, preferences and local backup copies are stored in app-private files. The local store is readable to Repform without a separate PIN.")
    Note("Walking uses motion sensors and a foreground notification. Optional GPS and heart rate require a separate start and permission for the selected walk. Widgets and notifications can display activity on your home or lock screen.")
    Detail("Motion",if(canTrack())"Allowed" else "Unavailable or denied")
    Detail("Notifications",if(getSystemService(NotificationManager::class.java).areNotificationsEnabled())"On" else "Off")
    Detail("Precise alarms",if(Build.VERSION.SDK_INT<31 || getSystemService(AlarmManager::class.java).canScheduleExactAlarms())"Allowed" else "Off")
    Detail("App installation",if(packageManager.canRequestPackageInstalls())"Allowed" else "Off")
    Link("Android app settings","Settings"){systemSettings()}
    Note(getString(R.string.health_privacy))
    if(Build.VERSION.SDK_INT>=34){
        for(p in listOf("READ_STEPS","WRITE_STEPS","WRITE_EXERCISE",
            "READ_WEIGHT","READ_SLEEP","READ_EXERCISE","READ_HEART_RATE","READ_DISTANCE","WRITE_NUTRITION","WRITE_WEIGHT","WRITE_HYDRATION")){
            Detail(p.replace('_',' '),if(checkSelfPermission("android.permission.health.$p")==android.content.pm.PackageManager.PERMISSION_GRANTED)"Allowed" else "Off")
        }
    }
    Link("Health Connect access"){health()}
    Note("Barcode and Latin label recognition use Google ML Kit on the device. No product lookup is sent to a server. Google SDKs can send diagnostics and usage metrics.")
    Note("Network · GitHub receives normal web request information such as IP address and app user agent for release checks and APK downloads. No workout database is sent. Automatic checks are optional.")
    Link("Update preferences"){updates.show()}
    Note("Exports · Android sends only the document you select to the file provider you choose. That provider may sync it. Plain backups include health data, photos and notes. Use a protected backup for sensitive data. Removing the app leaves exported files and existing Health Connect writes in place.")
    Link("Backup controls"){backups()}
    Link("Erase records or reset",color=Red){eraseRecords()}
    Link("Preview diagnostic report"){diagnosticReport()}
}

internal fun diagnosticText(version:String,api:Int,sensor:Boolean,notifications:Boolean)=listOf(
    "Repform $version","Android API $api","Step sensor available · $sensor","Notifications enabled · $notifications"
).joinToString("\n")
internal fun MainActivity.diagnosticReport()=open("Preview diagnostics"){
    val text=diagnosticText(BuildConfig.VERSION_NAME,Build.VERSION.SDK_INT,stepSensor()!=null,
        getSystemService(NotificationManager::class.java).areNotificationsEnabled())
    Note("Only the lines below will be exported. No device ID, names, logs, measurements, notes or photos.")
    Note(text)
    Wide("Save report","Download"){export("diagnostics.txt",text)}
}

internal fun MainActivity.glossary()=open("Training & chart guide"){
    for((title,detail) in listOf(
        "RIR and RPE" to "Reps in reserve estimates how many more reps you felt able to do. Two left corresponds to RPE 8 on the effort scale. Leave effort blank if unsure.",
        "Load and assistance" to "Dumbbells can be per hand. Added weight excludes body mass. Assistance is support, where a smaller number means less help.",
        "Volume" to "The sum of external weight × repetitions, counting both hands and sides. Holds and assisted work are excluded. Working volume also excludes warm-ups, drops and incomplete sets.",
        "Estimated max" to "A projection of one repetition from a regular set of 2–10 reps. Load × (1 + reps / 30). It is separate from actual lifting records.",
        "Superset" to "Two movements alternate before a rest. The lineup pairs a movement with the next one.",
        "Drop set" to "A lighter follow-up set attached to the previous set. It contributes volume without raising the next suggested load.",
        "AMRAP" to "As many reps as possible. A partial rep or early stop has its own result label.",
        "Line charts" to "Horizontal spacing follows dates. The vertical range uses the unit shown. The mean covers recorded points in the preceding seven calendar days including the current point. A dashed line marks a target or baseline. Open Table for exact values.",
        "Strength" to "Heaviest working load or least support per workout. The same-load chart shows the highest reps or seconds at that exact load. Farthest set shows metres.",
        "Body and sleep" to "Measurements use the chosen reading for each day. Sleep is hours on the wake date including entered naps. Ratings compare against your previous readings.",
        "Walking and drinks" to "Steps and walk minutes are daily totals. Health Connect has a separate chart. Water uses logged millilitres. Missing readings are omitted.",
        "Muscle workload" to "Color represents time since a logged set. Primary muscles receive one set and supporting muscles half. These are activity estimates, separate from reported soreness.",
        "Calendar and reports" to "Calendar symbols distinguish planned sessions from actual logs. Weekly volume sums logged loads. Compare corresponding periods and check missing days before interpreting changes."
    )){
        H(title,size=16);Note(detail)
    }
}
