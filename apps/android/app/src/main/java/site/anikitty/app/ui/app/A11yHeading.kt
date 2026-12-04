// Copyright 2026 fampep
// Licensed under the Apache License, Version 2.0. See the LICENSE file.

package site.anikitty.app.ui.app

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/** Marks a section title as a heading so TalkBack can jump between sections. */
internal fun Modifier.sectionHeading(): Modifier = semantics { heading() }
