package com.example.sos_project2

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.localbroadcastmanager.content.LocalBroadcastManager

class MainActivity : AppCompatActivity() {

    private lateinit var batteryText: TextView
    private lateinit var statusBtn: Button
    private lateinit var forceStopBtn: Button
    private lateinit var settingBtn: Button
    private lateinit var testBtn: Button
    private lateinit var usageBtn: Button

    private val uiUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val status = intent?.getStringExtra(BleService.EXTRA_STATUS) ?: ""
            val battery = intent?.getIntExtra(BleService.EXTRA_BATTERY, 0) ?: 0

            batteryText.text = "배터리: $battery%"
            statusBtn.text = status

            when {
                status.contains("SOS") -> {
                    statusBtn.setBackgroundColor(Color.RED)
                    forceStopBtn.visibility = View.VISIBLE
                }
                status.contains("일반") -> statusBtn.setBackgroundColor(Color.parseColor("#FFA500"))
                status.contains("연결됨") -> statusBtn.setBackgroundColor(Color.GREEN)
                else -> {
                    statusBtn.setBackgroundColor(Color.GRAY)
                    forceStopBtn.visibility = View.GONE
                }
            }

            if (status.contains("해제") || status.contains("종료")) {
                statusBtn.setBackgroundColor(Color.GREEN)
                forceStopBtn.visibility = View.GONE
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        batteryText = findViewById(R.id.tv_battery)
        statusBtn = findViewById(R.id.btn_status)
        forceStopBtn = findViewById(R.id.btn_force_stop)
        settingBtn = findViewById(R.id.btn_settings)
        testBtn = findViewById(R.id.test_button)
        usageBtn = findViewById(R.id.btn_usage)

        forceStopBtn.setOnClickListener {
            val serviceIntent = Intent(this, BleService::class.java).apply {
                action = BleService.ACTION_FORCE_STOP
            }
            startService(serviceIntent)
            Toast.makeText(this, "경보 및 문자 발송을 수동으로 중단했습니다.", Toast.LENGTH_SHORT).show()
            forceStopBtn.visibility = View.GONE
        }

        settingBtn.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }

        testBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage("테스트 메시지를 발송하시겠습니까?")
                .setPositiveButton("발송") { _, _ ->
                    val serviceIntent = Intent(this, BleService::class.java).apply {
                        action = BleService.ACTION_TEST_SMS
                    }
                    startService(serviceIntent)
                    Toast.makeText(this, "테스트 문자를 발송합니다.", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("취소", null)
                .show()
        }

        usageBtn.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("앱 사용법")
                .setMessage("1. 경보기 조작법\n- 긴급 구조 요청: 위험한 상황 시 버튼을 2초 이상 길게 누르세요.\n- 일반 도움 요청: 주위의 도움이 필요한 상황 시 버튼을 1초 누르세요.\n- 경보 해제: 잘못 눌렀거나 상황이 해제 되었을 때 버튼을 5초 이상 길게 누르거나 앱 내의 강제 종료 버튼을 누르세요.\n\n2. 자동 연결 및 점검\n- 앱 내 화면에서 연결을 확인 할 수 있습니다.(녹색이 정상 연결)\n- 테스트 발송으로 제대로 작동하는지 시험 할 수 있습니다.\n\n3. 설정 관리\n- 긴급 구조 요청을 보낼 번호를 입력합니다.\n(+ 버튼을 눌러 3명까지 등록 가능합니다.)\n- 메시지 내용을 입력하고 저장합니다.")
                .setPositiveButton("확인", null)
                .show()
        }
    }

    override fun onStart() {
        super.onStart()
        LocalBroadcastManager.getInstance(this).registerReceiver(
            uiUpdateReceiver, IntentFilter(BleService.ACTION_UPDATE_UI)
        )

        val intent = Intent(this, BleService::class.java).apply {
            action = BleService.ACTION_REQUEST_SYNC
        }
        startService(intent)
    }

    override fun onStop() {
        super.onStop()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(uiUpdateReceiver)
    }
}