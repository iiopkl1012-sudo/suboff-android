package com.suboff.android.ui

import android.content.res.Configuration

internal val Configuration.needsRoomForText: Boolean
    get() = (screenWidthDp in 1..359) || fontScale >= 1.3f
