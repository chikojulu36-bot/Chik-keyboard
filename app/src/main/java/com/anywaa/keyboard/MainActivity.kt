package com.anywaa.keyboard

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
import androidx.activity.result.contract.ActivityResultContracts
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

    private val dictionary = AnywaaDictionary()
