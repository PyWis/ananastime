package it.ananas.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Dopo un riavvio del telefono fa ripartire il timer se era in corso. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED &&
            Engine.load(c).phase != Engine.IDLE
        ) {
            TimerService.start(c)
        }
    }
}
