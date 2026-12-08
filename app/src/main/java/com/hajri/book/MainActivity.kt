package com.hajri.book

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {

    private val devCodeSecret = "Sanaullah@2004"
    private val demoOtpCode = "123456"

    private lateinit var labourContainer: LinearLayout
    private lateinit var monthHeader: TextView
    private lateinit var userBadge: TextView
    private var selectedMonth: String = ""
    private var activePhone: String? = null

    private val prefs by lazy {
        getSharedPreferences("hajri_book_secure_db", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val cal = Calendar.getInstance()
        selectedMonth = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        activePhone = prefs.getString("current_logged_in_phone", null)

        if (activePhone.isNullOrBlank()) {
            showAuthScreen()
        } else {
            showMainAppScreen(activePhone!!)
        }
    }

    private fun showAuthScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F4F6F9"))
            setPadding(36, 60, 36, 48)
        }

        val title = TextView(this).apply {
            text = "HAJRI BOOK"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#14532D"))
        }
        root.addView(title)

        val sub = TextView(this).apply {
            text = "Apna account chunein (Number + OTP)"
            textSize = 14f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, 8, 0, 28)
        }
        root.addView(sub)

        val loginBtn = makeButton("LOGIN (NUMBER + OTP)", "#14532D", Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 }
            setOnClickListener { showLoginDialog() }
        }
        root.addView(loginBtn)

        val registerBtn = makeButton("NEW REGISTER (NUMBER + OTP + CODE)", "#0284C7", Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { showRegisterDialog() }
        }
        root.addView(registerBtn)

        setContentView(root)
    }

    private fun showRegisterDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 28, 48, 12)
        }

        val phoneInput = EditText(this).apply {
            hint = "Mobile Number (10 digit)"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        box.addView(phoneInput)

        val otpInput = EditText(this).apply {
            hint = "OTP Enter Karein"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        box.addView(otpInput)

        val codeInput = EditText(this).apply {
            hint = "Developer Code"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        box.addView(codeInput)

        AlertDialog.Builder(this)
            .setTitle("Register Account")
            .setView(box)
            .setPositiveButton("VERIFY & REGISTER") { _, _ ->
                val phone = phoneInput.text.toString().trim()
                val otp = otpInput.text.toString().trim()
                val code = codeInput.text.toString().trim()

                if (phone.length < 10) {
                    Toast.makeText(this, "Sahi mobile number daalein", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (otp != demoOtpCode) {
                    Toast.makeText(this, "Galat OTP", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (code != devCodeSecret) {
                    Toast.makeText(this, "Developer code sahi nahi hai", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val registeredSet = prefs.getStringSet("registered_phones", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
                registeredSet.add(phone)
                prefs.edit()
                    .putStringSet("registered_phones", registeredSet)
                    .putString("current_logged_in_phone", phone)
                    .apply()

                activePhone = phone
                showMainAppScreen(phone)
                Toast.makeText(this, "Register safal hua!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun showLoginDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 28, 48, 12)
        }

        val phoneInput = EditText(this).apply {
            hint = "Registered Mobile Number"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        box.addView(phoneInput)

        val otpInput = EditText(this).apply {
            hint = "OTP Enter Karein"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        box.addView(otpInput)

        AlertDialog.Builder(this)
            .setTitle("Login (Number + OTP)")
            .setView(box)
            .setPositiveButton("LOGIN") { _, _ ->
                val phone = phoneInput.text.toString().trim()
                val otp = otpInput.text.toString().trim()

                val registeredSet = prefs.getStringSet("registered_phones", emptySet()) ?: emptySet()
                if (!registeredSet.contains(phone)) {
                    Toast.makeText(this, "Yeh number registered nahi hai. Pehle Register karein.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (otp != demoOtpCode) {
                    Toast.makeText(this, "Galat OTP", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                prefs.edit().putString("current_logged_in_phone", phone).apply()
                activePhone = phone
                showMainAppScreen(phone)
                Toast.makeText(this, "Login safal! History load ho gayi.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun showMainAppScreen(phone: String) {
        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F4F6F9"))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#14532D"))
            setPadding(36, 42, 36, 36)
        }

        val headerTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val appTitle = TextView(this).apply {
            text = "HAJRI BOOK"
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerTopRow.addView(appTitle)

        val logoutBtn = TextView(this).apply {
            text = "LOGOUT"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FDE68A"))
            setPadding(16, 8, 8, 8)
            setOnClickListener {
                prefs.edit().remove("current_logged_in_phone").apply()
                activePhone = null
                showAuthScreen()
            }
        }
        headerTopRow.addView(logoutBtn)
        topBar.addView(headerTopRow)

        userBadge = TextView(this).apply {
            text = "Account: $phone"
            textSize = 13f
            setTextColor(Color.parseColor("#BBF7D0"))
            setPadding(0, 4, 0, 2)
        }
        topBar.addView(userBadge)

        monthHeader = TextView(this).apply {
            text = "Mahina: $selectedMonth"
            textSize = 15f
            setTextColor(Color.parseColor("#D1FAE5"))
            setPadding(0, 4, 0, 16)
        }
        topBar.addView(monthHeader)

        val topBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val addLabourBtn = makeButton("+ NAYA LABOUR JODEIN", "#F59E0B", Color.BLACK).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = 12
            }
            setOnClickListener { showAddLabourDialog() }
        }
        topBtnRow.addView(addLabourBtn)

        val changeMonthBtn = makeButton("MAHINA BADLEIN", "#1E293B", Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = 12
            }
            setOnClickListener { showMonthPickerDialog() }
        }
        topBtnRow.addView(changeMonthBtn)

        topBar.addView(topBtnRow)
        mainLayout.addView(topBar)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        labourContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 60)
        }
        scrollView.addView(labourContainer)
        mainLayout.addView(scrollView)

        setContentView(mainLayout)
        refreshLabourList()
    }

    private fun getAllLabours(): JSONArray {
        val phoneKey = "labours_${activePhone ?: "default"}"
        val raw = prefs.getString(phoneKey, "[]") ?: "[]"
        return JSONArray(raw)
    }

    private fun saveAllLabours(arr: JSONArray) {
        val phoneKey = "labours_${activePhone ?: "default"}"
        prefs.edit().putString(phoneKey, arr.toString()).apply()
    }

    private fun showAddLabourDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }

        val nameInput = EditText(this).apply {
            hint = "Labour ka Naam"
        }
        box.addView(nameInput)

        val rateInput = EditText(this).apply {
            hint = "1 Din ki Dihadi ₹"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        box.addView(rateInput)

        val monthInput = EditText(this).apply {
            hint = "Mahina (e.g. December 2026)"
            setText(selectedMonth)
        }
        box.addView(monthInput)

        AlertDialog.Builder(this)
            .setTitle("Naya Labour Add Karein")
            .setView(box)
            .setPositiveButton("SAVE") { _, _ ->
                val name = nameInput.text.toString().trim()
                val rate = rateInput.text.toString().toDoubleOrNull() ?: 0.0
                val month = monthInput.text.toString().trim().ifEmpty { selectedMonth }

                if (name.isEmpty() || rate <= 0) {
                    Toast.makeText(this, "Naam aur sahi dihadi daalein", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val arr = getAllLabours()
                val obj = JSONObject().apply {
                    put("id", System.currentTimeMillis().toString())
                    put("name", name)
                    put("rate", rate)
                    put("month", month)
                    put("entries", JSONArray())
                }
                arr.put(obj)
                saveAllLabours(arr)
                selectedMonth = month
                monthHeader.text = "Mahina: $selectedMonth"
                refreshLabourList()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun showMonthPickerDialog() {
        val months = arrayOf(
            "January 2026", "February 2026", "March 2026", "April 2026",
            "May 2026", "June 2026", "July 2026", "August 2026",
            "September 2026", "October 2026", "November 2026", "December 2026",
            "January 2027", "February 2027", "March 2027", "Sabhi Mahine (All)"
        )

        AlertDialog.Builder(this)
            .setTitle("Mahina Chunein")
            .setItems(months) { _, which ->
                selectedMonth = months[which]
                monthHeader.text = "Mahina: $selectedMonth"
                refreshLabourList()
            }
            .show()
    }

    private fun refreshLabourList() {
        labourContainer.removeAllViews()
        val all = getAllLabours()
        var count = 0

        for (i in 0 until all.length()) {
            val labour = all.getJSONObject(i)
            val m = labour.optString("month", "")
            if (selectedMonth != "Sabhi Mahine (All)" && m != selectedMonth) continue

            count++
            labourContainer.addView(buildLabourCard(i, labour))
        }

        if (count == 0) {
            val emptyMsg = TextView(this).apply {
                text = "Is mahine ($selectedMonth) mein koi labour nahi hai.\nUpar '+ NAYA LABOUR JODEIN' par tap karein."
                textSize = 15f
                setTextColor(Color.DKGRAY)
                gravity = Gravity.CENTER
                setPadding(24, 80, 24, 24)
            }
            labourContainer.addView(emptyMsg)
        }
    }

    private fun buildLabourCard(index: Int, labour: JSONObject): LinearLayout {
        val name = labour.getString("name")
        val rate = labour.getDouble("rate")
        val month = labour.optString("month", selectedMonth)
        val entries = labour.getJSONArray("entries")

        var totalHajri = 0.0
        var totalPaisaLiya = 0.0

        for (j in 0 until entries.length()) {
            val e = entries.getJSONObject(j)
            totalHajri += e.optDouble("hajri", 0.0)
            totalPaisaLiya += e.optDouble("paisa", 0.0)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 28)
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#CBD5E1"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 24
            }
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val nameTv = TextView(this).apply {
            text = name
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleRow.addView(nameTv)

        val delBtn = TextView(this).apply {
            text = "DELETE"
            textSize = 12f
            setTextColor(Color.parseColor("#DC2626"))
            setPadding(16, 8, 8, 8)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("$name ka record delete karein?")
                    .setPositiveButton("HAAN") { _, _ ->
                        val arr = getAllLabours()
                        arr.remove(index)
                        saveAllLabours(arr)
                        refreshLabourList()
                    }
                    .setNegativeButton("NAHI", null)
                    .show()
            }
        }
        titleRow.addView(delBtn)
        card.addView(titleRow)

        val infoTv = TextView(this).apply {
            text = "Mahina: $month  |  1 Din Dihadi: ₹${formatNum(rate)}\nAb tak Hajri: ${formatNum(totalHajri)}  |  Liya Paisa: ₹${formatNum(totalPaisaLiya)}"
            textSize = 14f
            setTextColor(Color.parseColor("#334155"))
            setPadding(0, 10, 0, 20)
        }
        card.addView(infoTv)

        val btnRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val addHajriBtn = makeButton("+ HAJRI / PESA DALEIN", "#15803D", Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = 10
            }
            setOnClickListener { showAddOrEditEntryDialog(index, null) }
        }
        btnRow1.addView(addHajriBtn)

        val historyBtn = makeButton("TARIKH LIST (${entries.length()})", "#0284C7", Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = 10
            }
            setOnClickListener { showEntriesHistoryDialog(index) }
        }
        btnRow1.addView(historyBtn)
        card.addView(btnRow1)

        val hisabBtn = makeButton("TOTAL HISAB KAREIN", "#B45309", Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 16
            }
            setOnClickListener { showTotalHisabDialog(labour) }
        }
        card.addView(hisabBtn)

        return card
    }

    private fun showAddOrEditEntryDialog(labourIndex: Int, existingEntryIndex: Int?) {
        val all = getAllLabours()
        val labour = all.getJSONObject(labourIndex)
        val entries = labour.getJSONArray("entries")
        val existing = if (existingEntryIndex != null) entries.getJSONObject(existingEntryIndex) else null

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 28, 48, 12)
        }

        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH)
        var chosenDate = existing?.optString("date", sdf.format(cal.time)) ?: sdf.format(cal.time)

        val dateBtn = Button(this).apply {
            text = "Tarikh: $chosenDate (Badalne ke liye tap karein)"
            setOnClickListener {
                DatePickerDialog(
                    this@MainActivity,
                    { _, y, m, d ->
                        val c = Calendar.getInstance()
                        c.set(y, m, d)
                        chosenDate = sdf.format(c.time)
                        text = "Tarikh: $chosenDate"
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        }
        box.addView(dateBtn)

        val hajriLabel = TextView(this).apply {
            text = "\nHajri Chunein:"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }
        box.addView(hajriLabel)

        val hajriOptions = arrayOf(
            "0 Hajri (Sirf Paisa Liya / Chhutti)",
            "1 Hajri",
            "1.5 Hajri (Dedh Hajri)",
            "2 Hajri",
            "2.5 Hajri (Dhai Hajri)",
            "3 Hajri (Tin Hajri)"
        )
        val hajriValues = doubleArrayOf(0.0, 1.0, 1.5, 2.0, 2.5, 3.0)

        val initialHajri = existing?.optDouble("hajri", 1.0) ?: 1.0
        val defaultPos = hajriValues.indexOfFirst { kotlin.math.abs(it - initialHajri) < 0.001 }.let { if (it >= 0) it else 1 }

        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                hajriOptions
            )
            setSelection(defaultPos)
        }
        box.addView(spinner)

        val initialPaisa = existing?.optDouble("paisa", 0.0) ?: 0.0
        val paisaInput = EditText(this).apply {
            hint = "Is tarikh ko liya gaya paisa ₹"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (initialPaisa > 0.0) setText(formatNum(initialPaisa))
        }
        box.addView(paisaInput)

        val noteInput = EditText(this).apply {
            hint = "Note (optional)"
            setText(existing?.optString("note", "") ?: "")
        }
        box.addView(noteInput)

        val dialogTitle = if (existingEntryIndex != null) "Entry Badlein (Edit)" else "Tarikh-wise Hajri & Paisa"

        AlertDialog.Builder(this)
            .setTitle(dialogTitle)
            .setView(box)
            .setPositiveButton("SAVE") { _, _ ->
                val hVal = hajriValues[spinner.selectedItemPosition]
                val pVal = paisaInput.text.toString().toDoubleOrNull() ?: 0.0
                val note = noteInput.text.toString().trim()

                val entry = JSONObject().apply {
                    put("date", chosenDate)
                    put("hajri", hVal)
                    put("paisa", pVal)
                    put("note", note)
                }

                if (existingEntryIndex != null) {
                    entries.put(existingEntryIndex, entry)
                } else {
                    entries.put(entry)
                }

                saveAllLabours(all)
                refreshLabourList()
                Toast.makeText(this, "Record save ho gaya!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun showEntriesHistoryDialog(labourIndex: Int) {
        val all = getAllLabours()
        val labour = all.getJSONObject(labourIndex)
        val name = labour.getString("name")
        val entries = labour.getJSONArray("entries")

        if (entries.length() == 0) {
            Toast.makeText(this, "Abhi tak koi tarikh ki entry nahi hai", Toast.LENGTH_SHORT).show()
            return
        }

        val items = Array(entries.length()) { idx ->
            val e = entries.getJSONObject(idx)
            val d = e.optString("date", "")
            val h = formatNum(e.optDouble("hajri", 0.0))
            val p = formatNum(e.optDouble("paisa", 0.0))
            val n = e.optString("note", "")
            val notePart = if (n.isNotEmpty()) " ($n)" else ""
            "$d  |  Hajri: $h  |  Paisa: ₹$p$notePart"
        }

        AlertDialog.Builder(this)
            .setTitle("$name - Tarikh Record")
            .setItems(items) { _, which ->
                AlertDialog.Builder(this)
                    .setTitle("Kya karna hai?")
                    .setMessage(items[which])
                    .setPositiveButton("EDIT KAREIN") { _, _ ->
                        showAddOrEditEntryDialog(labourIndex, which)
                    }
                    .setNeutralButton("DELETE") { _, _ ->
                        entries.remove(which)
                        saveAllLabours(all)
                        refreshLabourList()
                    }
                    .setNegativeButton("CANCEL", null)
                    .show()
            }
            .setPositiveButton("BAND KAREIN", null)
            .show()
    }

    private fun showTotalHisabDialog(labour: JSONObject) {
        val name = labour.getString("name")
        val month = labour.optString("month", "")
        val rate = labour.getDouble("rate")
        val entries = labour.getJSONArray("entries")

        var totalHajri = 0.0
        var totalPaisa = 0.0
        val detailLines = StringBuilder()

        for (i in 0 until entries.length()) {
            val e = entries.getJSONObject(i)
            val d = e.optString("date", "")
            val h = e.optDouble("hajri", 0.0)
            val p = e.optDouble("paisa", 0.0)
            totalHajri += h
            totalPaisa += p
            detailLines.append("• $d : ${formatNum(h)} hajri, ₹${formatNum(p)} liya\n")
        }

        val totalKamai = totalHajri * rate
        val bakiHisab = totalKamai - totalPaisa

        val statusLine = if (bakiHisab >= 0) {
            "DENA BAKI (Net Payable): ₹${formatNum(bakiHisab)}"
        } else {
            "ADVANCE ZYADA LIYA HAI: ₹${formatNum(-bakiHisab)}"
        }

        val summary = """
            Labour Name: $name
            Mahina: $month
            1 Din ki Dihadi: ₹${formatNum(rate)}
            ----------------------------------
            Total Hajri: ${formatNum(totalHajri)}
            Total Kamai (${formatNum(totalHajri)} × ₹${formatNum(rate)}): ₹${formatNum(totalKamai)}
            Total Liya Gaya Paisa: ₹${formatNum(totalPaisa)}
            ----------------------------------
            $statusLine
            
            Tarikh-wise Details:
            ${if (detailLines.isEmpty()) "Koi entry nahi" else detailLines.toString()}
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("POORA HISAB - $name")
            .setMessage(summary)
            .setPositiveButton("THEEK HAI", null)
            .show()
    }

    private fun makeButton(label: String, bgHex: String, textColor: Int): Button {
        return Button(this).apply {
            text = label
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textColor)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 16f
            }
            setPadding(16, 20, 16, 20)
        }
    }

    private fun formatNum(v: Double): String {
        return if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.ENGLISH, "%.2f", v).trimEnd('0').trimEnd('.')
    }
}
