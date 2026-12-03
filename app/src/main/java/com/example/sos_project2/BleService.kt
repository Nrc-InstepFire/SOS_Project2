package com.example.sos_project2

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.telephony.SmsManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.polidea.rxandroidble2.RxBleClient
import com.polidea.rxandroidble2.scan.ScanSettings
import io.reactivex.android.schedulers.AndroidSchedulers
import io.reactivex.disposables.Disposable
import java.util.UUID

class BleService : Service() {

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_FORCE_STOP = "ACTION_FORCE_STOP"
        const val ACTION_TEST_SMS = "ACTION_TEST_SMS"
        const val ACTION_REQUEST_SYNC = "ACTION_REQUEST_SYNC"
        const val ACTION_UPDATE_UI = "ACTION_UPDATE_UI"

        const val EXTRA_STATUS = "EXTRA_STATUS"
        const val EXTRA_BATTERY = "EXTRA_BATTERY"
        const val EXTRA_IS_SOS = "EXTRA_IS_SOS"
    }

    private lateinit var rxBleClient: RxBleClient
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var emergencyManager: EmergencySmsManager

    private var lastStatus: String = "연결안됨"
    private var lastBatteryLevel: Int = 100
    private var scanDisposable: Disposable? = null
    private var connectionDisposable: Disposable? = null
    private val SOS_CHAR_UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
    private val uiResetHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        rxBleClient = RxBleClient.create(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        emergencyManager = EmergencySmsManager { getAndSendLocationSms(isTest = false) }
        startForegroundServiceNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startBleScan()
            ACTION_REQUEST_SYNC -> broadcastToUi(lastStatus, lastBatteryLevel, false)
            ACTION_FORCE_STOP -> {
                emergencyManager.onClearReceived()
                sendClearSms()
                lastStatus = "✅ 강제 종료 완료 (수동)"
                broadcastToUi(lastStatus, lastBatteryLevel, false)
                uiResetHandler.postDelayed({
                    lastStatus = "연결됨(정상)"
                    broadcastToUi(lastStatus, lastBatteryLevel, false)
                }, 3000)
            }
            ACTION_TEST_SMS -> getAndSendLocationSms(isTest = true)
        }
        return START_STICKY
    }

    private fun startForegroundServiceNotification() {
        val channelId = "SOS_SERVICE_CHANNEL"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "SOS 백그라운드", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        startForeground(1, NotificationCompat.Builder(this, channelId)
            .setContentTitle("SOS 경보기 연결 중")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build())
    }

    private fun startBleScan() {
        scanDisposable?.dispose()
        scanDisposable = rxBleClient.scanBleDevices(ScanSettings.Builder().build())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ result ->
                if (result.bleDevice.name == "SOS_ALARM") {
                    scanDisposable?.dispose()
                    connectToDevice(result.bleDevice)
                }
            }, { it.printStackTrace() })
    }

    private fun connectToDevice(device: com.polidea.rxandroidble2.RxBleDevice) {
        connectionDisposable = device.establishConnection(false)
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ connection ->
                lastStatus = "연결됨(정상)"
                broadcastToUi(lastStatus, lastBatteryLevel, false)
                connection.setupNotification(SOS_CHAR_UUID)
                    .flatMap { it }.subscribe({ handleReceivedData(String(it)) }, { it.printStackTrace() })
            }, { startBleScan() })
    }

    private fun handleReceivedData(data: String) {
        lastBatteryLevel = data.substringAfter("B").toIntOrNull() ?: lastBatteryLevel
        uiResetHandler.removeCallbacksAndMessages(null)

        if (data.contains("SOS!B")) {
            lastStatus = "🚨 긴급 SOS 발동! 🚨"
            emergencyManager.onSosReceived()
        } else if (data.contains("CLEAR!B")) {
            lastStatus = "✅ 상황 종료(기기 해제)"
            emergencyManager.onClearReceived()
            sendClearSms()
            uiResetHandler.postDelayed({ lastStatus = "연결됨(정상)"; broadcastToUi(lastStatus, lastBatteryLevel, false) }, 3000)
        } else if (data.contains("NORMAL!B")) {
            lastStatus = "🔔 일반 도움 요청"
            uiResetHandler.postDelayed({ lastStatus = "연결됨(정상)"; broadcastToUi(lastStatus, lastBatteryLevel, false) }, 3000)
        } else {
            lastStatus = "연결됨(정상)"
        }
        broadcastToUi(lastStatus, lastBatteryLevel, data.contains("SOS!B"))
    }

    private fun broadcastToUi(status: String, battery: Int, isSosActive: Boolean) {
        val intent = Intent(ACTION_UPDATE_UI).apply {
            putExtra(EXTRA_STATUS, status)
            putExtra(EXTRA_BATTERY, battery)
            putExtra(EXTRA_IS_SOS, isSosActive)
        }
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun getAndSendLocationSms(isTest: Boolean) {
        val prefs = getSharedPreferences("SOS_PREFS", Context.MODE_PRIVATE)
        val savedPhones = prefs.getString("TARGET_NUMBER", "01099963485") ?: "01099963485"
        val customMsg = prefs.getString("CUSTOM_MESSAGE", "오윤성님 SOS!") ?: "오윤성님 SOS!"

        val handler = Handler(Looper.getMainLooper())
        var sent = false
        val timeoutRunnable = Runnable { if (!sent) {
            savedPhones.split(",").filter { it.isNotBlank() }.forEach { sendSms(it, "도움이 필요합니다. $customMsg (위치 확인 불가)") }; sent = true
        } }
        handler.postDelayed(timeoutRunnable, 3000)

        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).addOnSuccessListener { loc ->
                if (!sent) {
                    handler.removeCallbacks(timeoutRunnable)
                    val mapLink = loc?.let { "https://maps.google.com/?q=${it.latitude},${it.longitude}" } ?: "위치 확인 불가"
                    val text = if (isTest) "테스트 메시지입니다. 기기가 정상 작동 중입니다. 확인 부탁드려요. 위치: $mapLink" else "$customMsg 긴급 상황입니다. 현재 위치에서 도움이 필요합니다. $mapLink"
                    savedPhones.split(",").filter { it.isNotBlank() }.forEach { sendSms(it, text) }
                    sent = true
                }
            }
        }
    }

    private fun sendClearSms() {
        val prefs = getSharedPreferences("SOS_PREFS", Context.MODE_PRIVATE)
        val phones = prefs.getString("TARGET_NUMBER", "01099963485") ?: "01099963485"
        val msg = "[상황 종료] 방금 전송된 SOS 구조 요청은 기기 오작동 및 상황 해제로 인해 안전이 확인되었습니다. 안심하시기 바랍니다."
        phones.split(",").filter { it.isNotBlank() }.forEach { sendSms(it, msg) }
    }

    private fun sendSms(num: String, txt: String) {
        try {
            val sm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) getSystemService(SmsManager::class.java) else SmsManager.getDefault()
            val parts = sm.divideMessage(txt)
            sm.sendMultipartTextMessage(num, null, parts, null, null)
            Log.d("SMS_DEBUG", "발송 성공 (Multipart): $num / 내용: $txt")
        } catch (e: Exception) { Log.e("SMS_DEBUG", "발송 실패: ${e.message}") }
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        super.onDestroy()
        scanDisposable?.dispose()
        connectionDisposable?.dispose()
        emergencyManager.cancelAllTimers()
    }

    inner class EmergencySmsManager(private val sendSms: () -> Unit) {
        private val h = Handler(Looper.getMainLooper())
        private var isSmsRunning = false

        private val repeatRunnable = object : Runnable {
            override fun run() {
                sendSms.invoke()
                h.postDelayed(this, 300000)
            }
        }

        fun onSosReceived() {
            if (isSmsRunning) return
            isSmsRunning = true
            sendSms.invoke()
            h.postDelayed(repeatRunnable, 180000)
        }

        fun onClearReceived() {
            isSmsRunning = false
            h.removeCallbacks(repeatRunnable)
        }

        fun cancelAllTimers() {
            isSmsRunning = false
            h.removeCallbacks(repeatRunnable)
        }
    }
}