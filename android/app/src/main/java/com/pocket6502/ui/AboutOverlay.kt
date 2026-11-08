package com.pocket6502.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable
import com.pocket6502.BuildConfig
import com.pocket6502.core.Pocket6502Constants

@Composable
fun AboutOverlay(onClose: () -> Unit) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketTheme.colors.Background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .fillMaxHeight(0.85f)
                .background(PocketTheme.colors.Panel, RoundedCornerShape(12.dp))
                .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(12.dp))
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ABOUT",
                    color = PocketTheme.colors.PhosphorBright,
                    fontSize = 16.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "CLOSE",
                    color = PocketTheme.colors.Phosphor,
                    fontSize = 12.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(PocketTheme.colors.PanelRaised, RoundedCornerShape(4.dp))
                        .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(4.dp))
                        .phosphorClickable { onClose() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "POCKET6502 v${BuildConfig.VERSION_NAME}",
                    color = PocketTheme.colors.PhosphorBright,
                    fontSize = 14.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Apple II emulator for Android",
                    color = PocketTheme.colors.PhosphorMuted,
                    fontSize = 12.sp,
                    fontFamily = Pocket6502FontFamily
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "OPEN HELP & USER GUIDE  \u203A",
                    color = PocketTheme.colors.PhosphorBright,
                    fontSize = 12.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PocketTheme.colors.PanelRaised, RoundedCornerShape(4.dp))
                        .border(1.dp, PocketTheme.colors.Phosphor, RoundedCornerShape(4.dp))
                        .phosphorClickable {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(Pocket6502Constants.HELP_URL)
                            )
                            context.startActivity(intent)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Opens in your browser",
                    color = PocketTheme.colors.PhosphorDim,
                    fontSize = 10.sp,
                    fontFamily = Pocket6502FontFamily,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    "OPEN SOURCE LICENSES",
                    color = PocketTheme.colors.Phosphor,
                    fontSize = 13.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "This application is licensed under the GNU General Public " +
                        "License version 3 (GPLv3). It incorporates modified AppleWin " +
                        "emulation software (GPL version 2 or later) and KEGS, the " +
                        "Apple IIgs emulator by Kent Dickey (GPLv3). You may redistribute " +
                        "and/or modify it under the terms of the GPL as published by the " +
                        "Free Software Foundation.",
                    color = PocketTheme.colors.PhosphorMuted,
                    fontSize = 11.sp,
                    fontFamily = Pocket6502FontFamily
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    "WORD LIST",
                    color = PocketTheme.colors.Phosphor,
                    fontSize = 13.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "The English words in INPUT \u2192 WORDS, and how common each is, " +
                        "are adapted from wordfreq by Robyn Speer: cut to the 50,000 " +
                        "commonest, with verbs, nouns and directions marked. wordfreq's " +
                        "data and this adapted list are under the Creative Commons " +
                        "Attribution-ShareAlike 4.0 licence (CC BY-SA 4.0).",
                    color = PocketTheme.colors.PhosphorMuted,
                    fontSize = 11.sp,
                    fontFamily = Pocket6502FontFamily
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "github.com/rspeer/wordfreq \u2197",
                    color = PocketTheme.colors.PhosphorBright,
                    fontSize = 12.sp,
                    fontFamily = Pocket6502FontFamily,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.phosphorClickable {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/rspeer/wordfreq")))
                    }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "creativecommons.org/licenses/by-sa/4.0 \u2197",
                    color = PocketTheme.colors.PhosphorBright,
                    fontSize = 12.sp,
                    fontFamily = Pocket6502FontFamily,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.phosphorClickable {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://creativecommons.org/licenses/by-sa/4.0/")))
                    }
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    "SOURCE CODE",
                    color = PocketTheme.colors.Phosphor,
                    fontSize = 13.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "The complete source code for this application, and the exact " +
                        "AppleWin and KEGS versions it is built from, is available at:",
                    color = PocketTheme.colors.PhosphorMuted,
                    fontSize = 11.sp,
                    fontFamily = Pocket6502FontFamily
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "gitlab.com/rainbowdev-studio/pocket6502#source-code \u2197",
                    color = PocketTheme.colors.PhosphorBright,
                    fontSize = 12.sp,
                    fontFamily = Pocket6502FontFamily,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.phosphorClickable {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://gitlab.com/rainbowdev-studio/pocket6502#source-code")
                        )
                        context.startActivity(intent)
                    }
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    "TRADEMARK NOTICE",
                    color = PocketTheme.colors.Phosphor,
                    fontSize = 13.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Pocket6502 is an independent project and is not affiliated with, " +
                        "endorsed by, or sponsored by Apple Inc. Apple and Apple II are " +
                        "trademarks of Apple Inc.",
                    color = PocketTheme.colors.PhosphorDim,
                    fontSize = 11.sp,
                    fontFamily = Pocket6502FontFamily
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    "DISCLAIMER",
                    color = PocketTheme.colors.Phosphor,
                    fontSize = 13.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Pocket6502 is an emulation engine only and does not include any " +
                        "copyrighted software. Users are solely responsible for ensuring " +
                        "that any software they load or download complies with applicable " +
                        "copyright laws in their jurisdiction. The developers do not condone " +
                        "or encourage piracy.",
                    color = PocketTheme.colors.PhosphorDim,
                    fontSize = 11.sp,
                    fontFamily = Pocket6502FontFamily
                )
            }
        }
    }
}
