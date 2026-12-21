package com.anywaa.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var txtEnabledStatus: TextView
    private lateinit var txtSelectedStatus: TextView
    private lateinit var btnEnableKeyboard: MaterialButton
    private lateinit var btnSelectKeyboard: MaterialButton
    private lateinit var radioThemeGroup: RadioGroup
    private lateinit var seekFontSize: SeekBar
    private lateinit var txtFontSizeValue: TextView
    private lateinit var switchHaptic: SwitchMaterial
    private lateinit var radioHapticIntensity: RadioGroup
    private lateinit var switchClickSound: SwitchMaterial
    private lateinit var switchAutoCaps: SwitchMaterial
    private lateinit var switchAutoCorrect: SwitchMaterial
    private lateinit var txtStatsSummary: TextView
    private lateinit var editNewDictionaryWord: EditText
    private lateinit var btnAddDictionaryWord: MaterialButton
    private lateinit var txtDictionaryList: TextView
    private lateinit var btnExportJson: MaterialButton

    private val prefs by lazy { getSharedPreferences("anywaa_keyboard_prefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtEnabledStatus = findViewById(R.id.txtEnabledStatus)
        txtSelectedStatus = findViewById(R.id.txtSelectedStatus)
        btnEnableKeyboard = findViewById(R.id.btnEnableKeyboard)
        btnSelectKeyboard = findViewById(R.id.btnSelectKeyboard)
        radioThemeGroup = findViewById(R.id.radioThemeGroup)
        seekFontSize = findViewById(R.id.seekFontSize)
        txtFontSizeValue = findViewById(R.id.txtFontSizeValue)
        switchHaptic = findViewById(R.id.switchHaptic)
        radioHapticIntensity = findViewById(R.id.radioHapticIntensity)
        switchClickSound = findViewById(R.id.switchClickSound)
        switchAutoCaps = findViewById(R.id.switchAutoCaps)
        switchAutoCorrect = findViewById(R.id.switchAutoCorrect)
        txtStatsSummary = findViewById(R.id.txtStatsSummary)
        editNewDictionaryWord = findViewById(R.id.editNewDictionaryWord)
        btnAddDictionaryWord = findViewById(R.id.btnAddDictionaryWord)
        txtDictionaryList = findViewById(R.id.txtDictionaryList)
        btnExportJson = findViewById(R.id.btnExportJson)

        setupListeners()
        loadSavedSettings()
        refreshCustomWords()
    }

    override fun onResume() {
        super.onResume()
        updateKeyboardStatus()
    }

    private fun setupListeners() {
        btnEnableKeyboard.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        btnSelectKeyboard.setOnClickListener {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        radioThemeGroup.setOnCheckedChangeListener { _, checkedId ->
            val themeName = when (checkedId) {
                R.id.radioThemeDark -> "DARK"
                R.id.radioThemeLight -> "LIGHT"
                else -> "DEFAULT_GREEN"
            }
            prefs.edit().putString("keyboard_theme", themeName).apply()
        }

        seekFontSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val size = 14 + progress
                txtFontSizeValue.text = "Key Label Size: ${size}sp"
                prefs.edit().putInt("font_size", size).apply()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        switchHaptic.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("haptic_enabled", isChecked).apply()
        }

        radioHapticIntensity.setOnCheckedChangeListener { _, checkedId ->
            val level = when (checkedId) {
                R.id.radioHapticLight -> 1
                R.id.radioHapticStrong -> 3
                else -> 2
            }
            prefs.edit().putInt("haptic_intensity", level).apply()
        }

        switchClickSound.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("sound_enabled", isChecked).apply()
        }

        switchAutoCaps.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("auto_caps", isChecked).apply()
        }

        switchAutoCorrect.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("auto_correct", isChecked).apply()
        }

        btnAddDictionaryWord.setOnClickListener {
            val word = editNewDictionaryWord.text.toString().trim()
            if (word.isNotEmpty()) {
                val words = getSavedWords().toMutableSet()
                words.add(word)
                prefs.edit().putStringSet("custom_words", words).apply()
                editNewDictionaryWord.text.clear()
                refreshCustomWords()
                Toast.makeText(this, "Added: $word", Toast.LENGTH_SHORT).show()
            }
        }

        btnExportJson.setOnClickListener {
            val json = JSONObject().apply {
                put("words", JSONArray(getSavedWords().toList()))
            }.toString(2)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Anywaa Dictionary", json))
            Toast.makeText(this, "Dictionary JSON copied to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSavedSettings() {
        val fontSize = prefs.getInt("font_size", 18)
        seekFontSize.progress = (fontSize - 14).coerceIn(0, 12)
        txtFontSizeValue.text = "Key Label Size: ${fontSize}sp"
        switchHaptic.isChecked = prefs.getBoolean("haptic_enabled", true)
        switchClickSound.isChecked = prefs.getBoolean("sound_enabled", true)
        switchAutoCaps.isChecked = prefs.getBoolean("auto_caps", true)
        switchAutoCorrect.isChecked = prefs.getBoolean("auto_correct", true)
    }

    private fun updateKeyboardStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val isEnabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val defaultIme = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val isSelected = defaultIme?.startsWith("$packageName/") == true

        txtEnabledStatus.text = if (isEnabled) "1. Keyboard Enabled: Ready" else "1. Keyboard Enabled: Not Enabled"
        txtEnabledStatus.setTextColor(
            ContextCompat.getColor(this, if (isEnabled) android.R.color.holo_green_dark else android.R.color.holo_red_dark)
        )

        txtSelectedStatus.text = if (isSelected) "2. Active Keyboard: Selected" else "2. Active Keyboard: Not Selected"
        txtSelectedStatus.setTextColor(
            ContextCompat.getColor(this, if (isSelected) android.R.color.holo_green_dark else android.R.color.holo_orange_dark)
        )
    }

    private fun getSavedWords(): Set<String> = prefs.getStringSet("custom_words", emptySet()) ?: emptySet()

    private fun refreshCustomWords() {
        val words = getSavedWords().sorted()
        txtStatsSummary.text = "Personal Dictionary (${words.size} words)"
        txtDictionaryList.text = if (words.isEmpty()) "No custom words added yet." else words.joinToString(", ")
    }
}
