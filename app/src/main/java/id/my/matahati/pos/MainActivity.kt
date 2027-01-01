package id.my.matahati.pos

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import id.my.matahati.pos.model.OutletItem
import id.my.matahati.pos.ui.screen.home.HomeScreen
import id.my.matahati.pos.ui.screen.login.LoginScreen
import id.my.matahati.pos.ui.screen.login.LoginViewModel
import id.my.matahati.pos.ui.theme.MobileMatahati_POSTheme

class MainActivity : ComponentActivity() {
    private var prefListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedPrefs = getSharedPreferences("pos_prefs", Context.MODE_PRIVATE)
        val gson = Gson()

        val applyKeepScreenOn = {
            val keepOn = sharedPrefs.getBoolean("keep_screen_on", true)
            if (keepOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        applyKeepScreenOn()

        prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "keep_screen_on") {
                applyKeepScreenOn()
            }
        }
        sharedPrefs.registerOnSharedPreferenceChangeListener(prefListener)

        setContent {
            MobileMatahati_POSTheme {
                var token by remember {
                    mutableStateOf(sharedPrefs.getString("auth_token", null))
                }

                if (token.isNullOrBlank()) {
                    val loginViewModel: LoginViewModel = viewModel()
                    LoginScreen(
                        viewModel = loginViewModel,
                        onLoginSuccess = { newToken, user ->
                            val tabletMode = sharedPrefs.getString("default_transaction_mode", "OFFLINE") ?: "OFFLINE"
                            val userOutletsList = user.outlets ?: emptyList()
                            val matchingOutlet = userOutletsList.find { outlet ->
                                val tType = outlet.transactionType?.uppercase() ?: ""
                                if (tType.isNotBlank()) {
                                    tType == tabletMode.uppercase()
                                } else {
                                    if (tabletMode.equals("ONLINE", ignoreCase = true)) {
                                        outlet.name.contains("BLTR", ignoreCase = true) || outlet.name.contains("ONLINE", ignoreCase = true)
                                    } else {
                                        !outlet.name.contains("BLTR", ignoreCase = true) && !outlet.name.contains("ONLINE", ignoreCase = true)
                                    }
                                }
                            } ?: userOutletsList.firstOrNull()

                            val defaultOutletId = matchingOutlet?.id?.toString() ?: user.nidOutlet ?: "1"
                            val defaultOutletName = matchingOutlet?.name ?: user.outletName ?: ""
                            val outletsJson = gson.toJson(userOutletsList)

                            sharedPrefs.edit()
                                .putString("auth_token", newToken)
                                .putString("user_id", user.id)
                                .putString("user_name", user.name)
                                .putString("nid_outlet", defaultOutletId)
                                .putString("outlet_name", defaultOutletName)
                                .putString("user_outlets", outletsJson)
                                .putBoolean("role_owner", user.roleOwner)
                                .putBoolean("role_spv", user.roleSpv)
                                .putBoolean("role_cashier", user.roleCashier)
                                .putBoolean("role_captain", user.roleCaptain)
                                .apply()
                            token = newToken
                            id.my.matahati.pos.data.remote.RetrofitClient.authToken = newToken
                        }
                    )
                } else {
                    id.my.matahati.pos.data.remote.RetrofitClient.authToken = token
                    
                    val userId = sharedPrefs.getString("user_id", null)
                    val userName = sharedPrefs.getString("user_name", "Kasir") ?: "Kasir"
                    val nidOutlet = sharedPrefs.getString("nid_outlet", null)
                    val savedOutletName = sharedPrefs.getString("outlet_name", null)
                    val roleOwner = sharedPrefs.getBoolean("role_owner", false)
                    val roleSpv = sharedPrefs.getBoolean("role_spv", false)
                    val roleCashier = sharedPrefs.getBoolean("role_cashier", true)
                    val roleCaptain = sharedPrefs.getBoolean("role_captain", false)

                    val outletsJson = sharedPrefs.getString("user_outlets", null)
                    val userOutlets: List<OutletItem> = remember(outletsJson, nidOutlet, savedOutletName) {
                        if (!outletsJson.isNullOrBlank()) {
                            try {
                                val type = object : TypeToken<List<OutletItem>>() {}.type
                                gson.fromJson(outletsJson, type) ?: emptyList()
                            } catch (e: Exception) {
                                emptyList()
                            }
                        } else if (!nidOutlet.isNullOrBlank() && !savedOutletName.isNullOrBlank()) {
                            val idInt = nidOutlet.toIntOrNull() ?: 1
                            listOf(OutletItem(id = idInt, name = savedOutletName))
                        } else {
                            emptyList()
                        }
                    }

                    HomeScreen(
                        userId = userId,
                        userName = userName,
                        nidOutlet = nidOutlet,
                        outletName = savedOutletName,
                        userOutlets = userOutlets,
                        roleOwner = roleOwner,
                        roleSpv = roleSpv,
                        roleCashier = roleCashier,
                        roleCaptain = roleCaptain,
                        onLogout = {
                            sharedPrefs.edit()
                                .remove("auth_token")
                                .remove("user_id")
                                .remove("user_name")
                                .remove("nid_outlet")
                                .remove("outlet_name")
                                .remove("user_outlets")
                                .remove("role_owner")
                                .remove("role_spv")
                                .remove("role_cashier")
                                .remove("role_captain")
                                .apply()
                            // Logout sengaja: keranjang tidak dibawa ke sesi berikutnya
                            id.my.matahati.pos.ui.screen.home.CartAutoSave.clear(this@MainActivity)
                            token = null
                        }
                    )
                }
            }
        }
    }
}
