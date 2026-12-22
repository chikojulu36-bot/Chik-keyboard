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

    private lateinit var keyboardPrefs: KeyboardPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        keyboardPrefs = KeyboardPrefs(this)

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

        loadSavedSettings()
        setupListeners()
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
            keyboardPrefs.theme = when (checkedId) {
                R.id.radioThemeDark -> KeyboardPrefs.THEME_DARK
                R.id.radioThemeLight -> KeyboardPrefs.THEME_CONTRAST
                else -> KeyboardPrefs.THEME_GREEN
            }
        }

        seekFontSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val size = 14 + progress
                txtFontSizeValue.text = "Key Label Size: ${size}sp"
                keyboardPrefs.keyFontSizeSp = size.toFloat()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        switchHaptic.setOnCheckedChangeListener { _, isChecked ->
            keyboardPrefs.hapticEnabled = isChecked
        }

        radioHapticIntensity.setOnCheckedChangeListener { _, checkedId ->
            keyboardPrefs.hapticIntensity = when (checkedId) {
                R.id.radioHapticLight -> KeyboardPrefs.HAPTIC_LIGHT
                R.id.radioHapticStrong -> KeyboardPrefs.HAPTIC_STRONG
                else -> KeyboardPrefs.HAPTIC_MEDIUM
            }
        }

        switchClickSound.setOnCheckedChangeListener { _, isChecked ->
            keyboardPrefs.clickSoundEnabled = isChecked
        }

        switchAutoCaps.setOnCheckedChangeListener { _, isChecked ->
            keyboardPrefs.autoCapsEnabled = isChecked
        }

        switchAutoCorrect.setOnCheckedChangeListener { _, isChecked ->
            keyboardPrefs.autoCorrectEnabled = isChecked
        }

        btnAddDictionaryWord.setOnClickListener {
            val word = editNewDictionaryWord.text.toString().trim()
            if (keyboardPrefs.addDictionaryWord(word)) {
                editNewDictionaryWord.text.clear()
                refreshCustomWords()
                Toast.makeText(this, "Added: $word", Toast.LENGTH_SHORT).show()
            }
        }

        btnExportJson.setOnClickListener {
            val json = keyboardPrefs.exportToJsonString()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Anywaa Dictionary", json))
            Toast.makeText(this, "Dictionary JSON copied to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSavedSettings() {
        val fontSize = keyboardPrefs.keyFontSizeSp.toInt()
        seekFontSize.progress = (fontSize - 14).coerceIn(0, 12)
        txtFontSizeValue.text = "Key Label Size: ${fontSize}sp"
        switchHaptic.isChecked = keyboardPrefs.hapticEnabled
        switchClickSound.isChecked = keyboardPrefs.clickSoundEnabled
        switchAutoCaps.isChecked = keyboardPrefs.autoCapsEnabled
        switchAutoCorrect.isChecked = keyboardPrefs.autoCorrectEnabled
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

    private fun refreshCustomWords() {
        val words = keyboardPrefs.getPersonalDictionary().sorted()
        txtStatsSummary.text = "Personal Dictionary (${words.size} words)"
        txtDictionaryList.text = if (words.isEmpty()) "No custom words added yet." else words.joinToString(", ")
    }
}
