package com.ellisjfrank.slippod.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast

fun showMessage(message: String, context: Context) {
    Handler(Looper.getMainLooper()).post {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}