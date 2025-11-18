package com.devbrackets.rive.sample

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.devbrackets.rive.components.AnimationTrigger
import com.devbrackets.rive.components.ExampleAnimation
import com.devbrackets.rive.components.ExampleAnimationType
import com.devbrackets.rive.R

@Composable
fun SimpleExample(animationType: MutableState<ExampleAnimationType>) {
//    val animationType = remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Satisfied) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2F5373))
            .systemBarsPadding(),
    ) {
        ExampleAnimation(
            type = animationType,
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
        )

        IconButton(
            onClick = {
                animationType.value = animationType.value.next()
            },
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.BottomEnd)
        ) {
            Image(
                painter = painterResource(id = R.mipmap.ic_max_token),
                contentDescription = "Next Type",
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

/**
 * Cycle to the "next" type
 */
private fun ExampleAnimationType.next(): ExampleAnimationType {
    return when (this) {
        ExampleAnimationType.Blink -> ExampleAnimationType.LookLeft
        ExampleAnimationType.LookLeft -> ExampleAnimationType.LookRight
        ExampleAnimationType.LookRight -> ExampleAnimationType.Scared
        ExampleAnimationType.Scared -> ExampleAnimationType.Sleepy
        ExampleAnimationType.Sleepy -> ExampleAnimationType.Shy
        ExampleAnimationType.Shy -> ExampleAnimationType.SadNew
        ExampleAnimationType.SadNew -> ExampleAnimationType.Repair
        ExampleAnimationType.Repair -> ExampleAnimationType.Satisfied
        ExampleAnimationType.Satisfied -> ExampleAnimationType.Panic
        ExampleAnimationType.Panic -> ExampleAnimationType.Blink
    }
}