package com.wattwise.domain.engine

// Shown on the "How predictions work" screen and in info sheets later.
object Methodology {
    val steps = listOf(
        "We compare your meter readings over time, adding back any electricity you bought, to work out how much you used.",
        "We average your usage over the last 30 days to find your typical day.",
        "We estimate your units right now by subtracting that typical usage since your last reading.",
        "We divide those units by your typical day to predict when they'll run out, and show a best-to-worst-case range.",
        "Confidence depends on how many days of readings we have, how steady your usage is, and how recent your last reading is.",
    )

    // Plain-English versions of the insight rules, shown in the explainer card.
    val insightRules = listOf(
        "Trend compares your average daily usage over the last 7 days with the 7 days before. A change of less than 10% counts as steady.",
        "A day is flagged as unusual when it is more than about two normal swings away from your usual day over the last four weeks.",
        "Appliance figures multiply each appliance's power by the hours per day you told us. They are estimates, not measurements.",
        "Charts draw measured days as solid bars and estimated days as outlined bars. A day is estimated when we only know the total between two readings.",
    )

    const val DISCLAIMER =
        "Measured values come from readings and purchases you entered. " +
                "Estimated values are WattWise's best calculation. They are not meter readings, and real usage may differ."
}