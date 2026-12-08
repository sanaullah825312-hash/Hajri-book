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
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private val devCodeSecret = "Sanaullah@2004"

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var labourContainer: LinearLayout
    private lateinit var monthHeader: TextView
    private lateinit var userBadge: TextView
    private var selectedMonth: String = ""
    private var activePhone: String? = null

    private var storedVerificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    private val prefs by lazy {
        getSharedPreferences("hajri_book_cloud_cache", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val cal = Calendar.getInstance()
        selectedMonth = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)

        val currentUser = auth.currentUser
        val savedPhone = prefs.getString("current_logged_in_phone", null)

        if (currentUser != null && !savedPhone.isNullOrBlank()) {
            activePhone = savedPhone
            showMainAppScreen(savedPhone)
            syncFromCloud(savedPhone)
        } else {
            showAuthScreen()
        }
    }

    private fun normalizeIndianPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "+91$digits"
            raw.startsWith("+") && digits.length >= 10 -> "+$digits"
            else -> ""
        }
    }

    private fun makeButton(label: String, bgHex: String, textColor: Int): Button {
        return Button(this).apply {
            text = label
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textColor)
            background = GradientDrawable().apply {
                cornerRadius = 20f
                setColor(Color.parseColor(bgHex))
            }
            setPadding(24, 24, 24, 24)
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
            text = "Real-Time OTP & Cloud History Sync"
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
            setOnClickListener { showOtpAuthDialog(isRegister = false) }
        }
        root.addView(loginBtn)

        val registerBtn = makeButton("NEW REGISTER (NUMBER + OTP + CODE)", "#0284C7", Color.WHITE).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { showOtpAuthDialog(isRegister = true) }
        }
        root.addView(registerBtn)

        setContentView(root)
    }

    private fun showOtpAuthDialog(isRegister: Boolean) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 28, 48, 12)
        }

        val phoneInput = EditText(this).apply {
            hint = "Mobile Number (e.g. 9876543210)"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        box.addView(phoneInput)

        val codeInput = if (isRegister) {
            EditText(this).apply {
                hint = "Developer Code"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }.also { box.addView(it) }
        } else null

        val sendOtpBtn = Button(this).apply {
            text = "SEND REAL OTP"
        }
        box.addView(sendOtpBtn)

        val otpInput = EditText(this).apply {
            hint = "SMS se aaya 6-digit OTP daalein"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        box.addView(otpInput)

        sendOtpBtn.setOnClickListener {
            val formattedPhone = normalizeIndianPhone(phoneInput.text.toString().trim())
            if (formattedPhone.isEmpty()) {
                Toast.makeText(this, "Sahi mobile number daalein", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (isRegister) {
                val enteredCode = codeInput?.text?.toString()?.trim() ?: ""
                if (enteredCode != devCodeSecret) {
                    Toast.makeText(this, "Developer code sahi nahi hai", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
            }

            sendRealOtp(formattedPhone)
        }

        val dialogTitle = if (isRegister) "Register Account" else "Login (Number + OTP)"

        AlertDialog.Builder(this)
            .setTitle(dialogTitle)
            .setView(box)
            .setPositiveButton("VERIFY & CONTINUE") { _, _ ->
                val formattedPhone = normalizeIndianPhone(phoneInput.text.toString().trim())
                val otpText = otpInput.text.toString().trim()

                if (formattedPhone.isEmpty()) {
                    Toast.makeText(this, "Sahi mobile number daalein", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (isRegister) {
                    val enteredCode = codeInput?.text?.toString()?.trim() ?: ""
                    if (enteredCode != devCodeSecret) {
                        Toast.makeText(this, "Developer code sahi nahi hai", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                }

                val verId = storedVerificationId
                if (verId.isNullOrBlank() || otpText.length < 4) {
                    Toast.makeText(this, "Pehle OTP bhejein aur sahi OTP daalein", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val credential = PhoneAuthProvider.getCredential(verId, otpText)
                signInWithPhoneCredential(formattedPhone, credential, isRegister)
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun sendRealOtp(phoneNumber: String) {
        Toast.makeText(this, "$phoneNumber par OTP bheja ja raha hai...", Toast.LENGTH_SHORT).show()

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(this)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    signInWithPhoneCredential(phoneNumber, credential, isRegister = false)
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    Toast.makeText(
                        this@MainActivity,
                        "OTP bhejne mein dikkat: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    storedVerificationId = verificationId
                    resendToken = token
                    Toast.makeText(
                        this@MainActivity,
                        "OTP bhej diya gaya hai. Enter karke Verify dabayein.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            })

        if (resendToken != null) {
            builder.setForceResendingToken(resendToken!!)
        }

        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    private fun signInWithPhoneCredential(
        phoneNumber: String,
        credential: PhoneAuthCredential,
        isRegister: Boolean
    ) {
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (!task.isSuccessful) {
                    Toast.makeText(
                        this,
                        "OTP verify nahi ho saka: ${task.exception?.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                    return@addOnCompleteListener
                }

                val userDocRef = db.collection("hajri_users").document(phoneNumber)
                userDocRef.get().addOnSuccessListener { doc ->
                    if (!isRegister && !doc.exists()) {
                        Toast.makeText(
                            this,
                            "Yeh number registered nahi hai. Pehle Register karein.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@addOnSuccessListener
                    }

                    val existingJson = doc.getString("laboursJson") ?: "[]"

                    if (isRegister) {
                        val initialData = hashMapOf<String, Any>(
                            "phone" to phoneNumber,
                            "updatedAt" to System.currentTimeMillis(),
                            "laboursJson" to existingJson
                        )
                        userDocRef.set(initialData).addOnCompleteListener {
                            activePhone = phoneNumber
                            prefs.edit()
                                .putString("current_logged_in_phone", phoneNumber)
                                .putString("labours_$phoneNumber", existingJson)
                                .apply()
                            showMainAppScreen(phoneNumber)
                            Toast.makeText(this, "Register safal! Cloud ready hai.", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        activePhone = phoneNumber
                        prefs.edit()
                            .putString("current_logged_in_phone", phoneNumber)
                            .putString("labours_$phoneNumber", existingJson)
                            .apply()
                        showMainAppScreen(phoneNumber)
                        Toast.makeText(this, "Login safal! Cloud data sync ho gaya.", Toast.LENGTH_SHORT).show()
                    }
                }.addOnFailureListener {
                    activePhone = phoneNumber
                    prefs.edit().putString("current_logged_in_phone", phoneNumber).apply()
                    showMainAppScreen(phoneNumber)
                    syncFromCloud(phoneNumber)
                }
            }
    }

    private fun syncFromCloud(phoneNumber: String) {
        db.collection("hajri_users").document(phoneNumber).get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val cloudJson = doc.getString("laboursJson")
                    if (!cloudJson.isNullOrBlank()) {
                        prefs.edit().putString("labours_$phoneNumber", cloudJson).apply()
                        refreshLabourList()
                    }
                }
            }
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
                auth.signOut()
                prefs.edit().remove("current_logged_in_phone").apply()
                activePhone = null
                showAuthScreen()
            }
        }
        headerTopRow.addView(logoutBtn)
        topBar.addView(headerTopRow)

        userBadge = TextView(this).apply {
            text = "Cloud Account: $phone"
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
        val phone = activePhone ?: return
        val jsonStr = arr.toString()
        prefs.edit().putString("labours_$phone", jsonStr).apply()

        val payload = hashMapOf<String, Any>(
            "phone" to phone,
            "laboursJson" to jsonStr,
            "updatedAt" to System.currentTimeMillis()
        )
        db.collection("hajri_users").document(phone).set(payload)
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
                text = "Is mahine ($selectedMonth) mein koi labour nahi hai.\nUpar '+ N