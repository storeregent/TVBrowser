package dev.tvbrowse.browser.feature.settings

import dev.tvbrowse.browser.core.engine.Distribution

/** Only Play-distribution builds expose the control. */
fun safeBrowsingAvailable(distribution: Distribution): Boolean = distribution == Distribution.Gms
