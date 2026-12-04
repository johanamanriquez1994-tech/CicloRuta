package com.cicloruta.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import org.json.JSONObject

class WearMessageService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != PhoneLink.PATH_STATE) return
        val json = runCatching {
            JSONObject(String(messageEvent.data, Charsets.UTF_8))
        }.getOrNull() ?: return
        PhoneLink.update(json)
    }
}
