package org.unishiasy.vehiclelog

import android.app.Application
import android.content.Context
import org.unishiasy.vehiclelog.ui.settings.LocaleContextWrapper

class VehicleLedgerApplication : Application() {
    val container by lazy { AppContainer(this) }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleContextWrapper.wrap(base))
    }
}
