package com.example.sos_project2

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    private lateinit var phoneContainer: LinearLayout
    private lateinit var btnAddPhone: TextView
    private lateinit var etMessage: EditText
    private lateinit var btnSave: TextView

    private val PREFS_NAME = "SOS_PREFS"
    private val KEY_PHONE = "TARGET_NUMBER"
    private val KEY_MESSAGE = "CUSTOM_MESSAGE"

    private val phoneInputList = ArrayList<EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        phoneContainer = findViewById(R.id.phone_container)
        btnAddPhone = findViewById(R.id.btn_add_phone)
        etMessage = findViewById(R.id.et_settings_message)
        btnSave = findViewById(R.id.btn_settings_save)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedPhones = prefs.getString(KEY_PHONE, "01099963485") ?: "01099963485"
        etMessage.setText(prefs.getString(KEY_MESSAGE, "오윤성님 SOS!"))

        val phoneArray = savedPhones.split(",").filter { it.isNotBlank() }
        if (phoneArray.isEmpty()) {
            addPhoneInputRow("")
        } else {
            for (phone in phoneArray) {
                addPhoneInputRow(phone)
            }
        }

        btnAddPhone.setOnClickListener {
            if (phoneInputList.size >= 3) {
                Toast.makeText(this, "보호자 연락처는 최대 3개까지만 등록 가능합니다.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            addPhoneInputRow("")
        }

        btnSave.setOnClickListener {
            val phoneList = ArrayList<String>()
            for (editText in phoneInputList) {
                val num = editText.text.toString().trim()
                if (num.isNotEmpty()) {
                    phoneList.add(num)
                }
            }

            val inputMessage = etMessage.text.toString().trim()

            if (phoneList.isEmpty() || inputMessage.isEmpty()) {
                Toast.makeText(this, "최소 1개 이상의 연락처와 문구를 입력해야 합니다.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val combinedPhones = phoneList.joinToString(",")

            prefs.edit().apply {
                putString(KEY_PHONE, combinedPhones)
                putString(KEY_MESSAGE, inputMessage)
                apply()
            }

            Toast.makeText(this, "설정이 저장되었습니다.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    // [완벽 교정] 코틀린 공식 프로퍼티 표기법 및 그래픽 패키지 메서드 연동 구조 반영
    private fun addPhoneInputRow(phoneNumber: String) {
        val context = this
        val rowLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 8, 0, 8) }
        }

        val editText = EditText(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                minimumHeight = 54.toPx(context)
            }
            hint = "보호자 번호 입력"
            setText(phoneNumber)
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            background = resources.getDrawable(android.R.drawable.editbox_background_normal, null)
            setPadding(16.toPx(context), 0, 16.toPx(context), 0)
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }

        // [교정 완결] 자바 컴파일 에러 원인 요소(텍스트, 폰트단위, 컬러) 전면 수정
        val deleteButton = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(12.toPx(context), 0, 0, 0)
                minimumHeight = 54.toPx(context)
            }

            // 코틀린 표준 함수 호출 방식으로 전면 정형화
            setText("삭제")
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(resources.getColor(android.R.color.white, null))

            // 배경 런타임 그리기 리소스 지정 및 스타일 정리
            background = resources.getDrawable(android.R.drawable.btn_default, null)
            setBackgroundColor(Color.parseColor("#DC3545"))
            gravity = Gravity.CENTER
            setPadding(16.toPx(context), 0, 16.toPx(context), 0)

            contentDescription = "현재 연락처 항목 삭제"
            isClickable = true
            isFocusable = true

            setOnClickListener {
                if (phoneInputList.size <= 1) {
                    Toast.makeText(context, "최소 1개의 연락처는 남아있어야 합니다.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                phoneContainer.removeView(rowLayout)
                phoneInputList.remove(editText)
            }
        }

        rowLayout.addView(editText)
        rowLayout.addView(deleteButton)
        phoneContainer.addView(rowLayout)
        phoneInputList.add(editText)
    }

    private fun Int.toPx(context: Context): Int = (this * context.resources.displayMetrics.density).toInt()
}