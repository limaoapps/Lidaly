package com.example.util

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TechVisit
import com.example.data.TechVisitStatus
import com.example.data.WorkOrder
import com.example.data.WorkOrderStatus
import java.util.Calendar
import java.util.Locale

class AlertBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(LocalAlertScheduler.EXTRA_TITLE) ?: return
        val message = intent.getStringExtra(LocalAlertScheduler.EXTRA_MESSAGE) ?: return
        val notificationId = intent.getIntExtra(LocalAlertScheduler.EXTRA_NOTIF_ID, 1001)
        val targetOsId = intent.getStringExtra(LocalAlertScheduler.EXTRA_OS_ID)
        val targetVisitId = intent.getStringExtra(LocalAlertScheduler.EXTRA_VISIT_ID)
        val alertType = intent.getStringExtra(LocalAlertScheduler.EXTRA_ALERT_TYPE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        LocalAlertScheduler.ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = LocalAlertScheduler.ACTION_OPEN_ALERT
            data = android.net.Uri.parse("lidaly://alert/$notificationId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!targetOsId.isNullOrBlank()) putExtra(LocalAlertScheduler.EXTRA_OS_ID, targetOsId)
            if (!targetVisitId.isNullOrBlank()) putExtra(LocalAlertScheduler.EXTRA_VISIT_ID, targetVisitId)
            if (!alertType.isNullOrBlank()) putExtra(LocalAlertScheduler.EXTRA_ALERT_TYPE, alertType)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, LocalAlertScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lidaly)
            .setColor(0xFF0F3D75.toInt())
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}

object LocalAlertScheduler {
    const val CHANNEL_ID = "autonomo_pro_alerts"
    const val ACTION_OPEN_ALERT = "com.example.ACTION_OPEN_ALERT"
    const val EXTRA_TITLE = "alert_title"
    const val EXTRA_MESSAGE = "alert_message"
    const val EXTRA_NOTIF_ID = "alert_notif_id"
    const val EXTRA_OS_ID = "alert_os_id"
    const val EXTRA_VISIT_ID = "alert_visit_id"
    const val EXTRA_ALERT_TYPE = "alert_type"

    private const val PREFS_NAME = "autonomo_pro_alarm_ids"
    private const val KEY_IDS = "scheduled_ids"
    private val localeBr = Locale.Builder().setLanguage("pt").setRegion("BR").build()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Alertas de OS e Visitas",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Avisos na barra do celular para horários de OS, atrasos e visitas técnicas."
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    /**
     * Cancels previously scheduled alarms and schedules fresh status-bar alerts for upcoming
     * scheduled Work Orders and Tech Visits (15 min before, at exact time, and 5 min after if still closed).
     */
    fun syncAlarms(
        context: Context,
        workOrders: List<WorkOrder>,
        techVisits: List<TechVisit>,
    ) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val oldIds = prefs.getStringSet(KEY_IDS, emptySet())?.toSet().orEmpty()

        oldIds.forEach { rawId ->
            val reqCode = rawId.toIntOrNull() ?: return@forEach
            val cancelIntent = Intent(context, AlertBroadcastReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context,
                reqCode,
                cancelIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }

        val now = System.currentTimeMillis()
        val maxWindow = now + 30L * 24L * 60L * 60L * 1000L // next 30 days
        val newIds = mutableSetOf<String>()

        fun scheduleAt(
            key: String,
            triggerAtMillis: Long,
            title: String,
            message: String,
            osId: String? = null,
            visitId: String? = null,
            alertType: String? = null,
        ) {
            if (triggerAtMillis <= now + 5_000L || triggerAtMillis > maxWindow) return
            val reqCode = (key.hashCode() and 0x7FFFFFFF).coerceAtLeast(10)
            val intent = Intent(context, AlertBroadcastReceiver::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_MESSAGE, message)
                putExtra(EXTRA_NOTIF_ID, reqCode)
                if (!osId.isNullOrBlank()) putExtra(EXTRA_OS_ID, osId)
                if (!visitId.isNullOrBlank()) putExtra(EXTRA_VISIT_ID, visitId)
                if (!alertType.isNullOrBlank()) putExtra(EXTRA_ALERT_TYPE, alertType)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
                newIds += reqCode.toString()
            } catch (_: SecurityException) {
                // Ignored if restricted by OS policy
            }
        }

        workOrders.forEach { os ->
            if (os.statusEnum == WorkOrderStatus.SCHEDULED) {
                val atMillis = parseDateTimeMillis(os.scheduledDate, os.scheduledTime) ?: return@forEach
                val timeLabel = os.scheduledTime?.takeIf { it.isNotBlank() }?.let { " às $it" } ?: ""
                scheduleAt(
                    key = "os_pre_${os.id}_${os.scheduledDate}_${os.scheduledTime}",
                    triggerAtMillis = atMillis - 15L * 60L * 1000L,
                    title = "Em 15 min: ${os.osNumber}",
                    message = "${os.clientName} (${os.serviceType}) — agendada para hoje$timeLabel.",
                    osId = os.id,
                    alertType = "OS",
                )
                scheduleAt(
                    key = "os_now_${os.id}_${os.scheduledDate}_${os.scheduledTime}",
                    triggerAtMillis = atMillis,
                    title = "Hora de iniciar ${os.osNumber}",
                    message = "${os.clientName} — toque para abrir a OS e começar o atendimento.",
                    osId = os.id,
                    alertType = "OS",
                )
                scheduleAt(
                    key = "os_late_${os.id}_${os.scheduledDate}_${os.scheduledTime}",
                    triggerAtMillis = atMillis + 5L * 60L * 1000L,
                    title = "OS atrasada: ${os.osNumber}",
                    message = "${os.clientName} estava marcada para ${os.scheduledDate}$timeLabel e ainda não foi iniciada.",
                    osId = os.id,
                    alertType = "OS",
                )
            } else if (os.statusEnum == WorkOrderStatus.COMPLETED && !os.nextMaintenanceDate.isNullOrBlank()) {
                val retMillis = parseDateTimeMillis(os.nextMaintenanceDate, "09:00") ?: return@forEach
                scheduleAt(
                    key = "os_ret_${os.id}_${os.nextMaintenanceDate}",
                    triggerAtMillis = retMillis,
                    title = "Retorno / Manutenção hoje",
                    message = "${os.clientName} (${os.osNumber} — ${os.serviceType}). Envie um lembrete no WhatsApp!",
                    osId = os.id,
                    alertType = "OS",
                )
            }
        }

        techVisits.forEach { visit ->
            if (visit.statusEnum != TechVisitStatus.SCHEDULED) return@forEach
            val atMillis = parseDateTimeMillis(visit.scheduledDate, visit.scheduledTime) ?: return@forEach
            val timeLabel = visit.scheduledTime.takeIf { it.isNotBlank() }?.let { " às $it" } ?: ""
            scheduleAt(
                key = "visit_pre_${visit.id}_${visit.scheduledDate}_${visit.scheduledTime}",
                triggerAtMillis = atMillis - 15L * 60L * 1000L,
                title = "Visita técnica em 15 min",
                message = "${visit.clientName} — marcada para hoje$timeLabel.",
                visitId = visit.id,
                alertType = "VISIT",
            )
            scheduleAt(
                key = "visit_now_${visit.id}_${visit.scheduledDate}_${visit.scheduledTime}",
                triggerAtMillis = atMillis,
                title = "Visita técnica agora",
                message = "${visit.clientName} (${visit.clientAddress}).",
                visitId = visit.id,
                alertType = "VISIT",
            )
        }

        prefs.edit().putStringSet(KEY_IDS, newIds).apply()
    }

    private fun parseDateTimeMillis(dateBr: String, timeHm: String?): Long? {
        val cal = BrazilUtils.parseDateBr(dateBr) ?: return null
        val parts = timeHm?.trim()?.split(":")
        val hour = parts?.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 } ?: 9
        val min = parts?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, min)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
