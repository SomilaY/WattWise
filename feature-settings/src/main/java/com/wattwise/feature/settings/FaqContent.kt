package com.wattwise.feature.settings

import com.wattwise.domain.engine.AlertEvaluator
import com.wattwise.domain.model.UserSettings

data class FaqItem(val question: String, val answer: String)
data class FaqSection(val title: String, val items: List<FaqItem>)

// Built by a function (not a constant list) so a few answers can quote real values from the app.
// If you change a default, the FAQ changes with it.
fun faqSections(): List<FaqSection> {
    val defaults = UserSettings()
    val quietStart = String.format("%02d:00", AlertEvaluator.QUIET_START_HOUR)
    val quietEnd = String.format("%02d:00", AlertEvaluator.QUIET_END_HOUR)

    return listOf(
        FaqSection(
            title = "The basics",
            items = listOf(
                FaqItem(
                    "How does WattWise know how much electricity I have left?",
                    "It doesn't read your meter. You tell it what your meter shows (a reading) and what you buy (a purchase). " +
                            "WattWise works out how fast you use electricity between readings, then estimates how many units are left right now and when they'll run out.\n\n" +
                            "That makes the countdown an estimate, not a meter reading, and the app always labels it that way.",
                ),
                FaqItem(
                    "What's the difference between measured and estimated?",
                    "Measured means the number comes straight from something you entered, like a meter reading or a purchase. It's shown with a solid dot or a solid bar.\n\n" +
                            "Estimated means WattWise calculated it, for example by spreading your usage across the days between two readings, or by predicting forward. " +
                            "It's shown with a hollow dot or an outlined bar.",
                ),
                FaqItem(
                    "How often should I add a meter reading?",
                    "The more often, the more accurate your countdown. A reading every day or two works best.\n\n" +
                            "If your readings are several days apart, WattWise still works, but the daily figures are spread out between them and labelled as estimates. " +
                            "WattWise nudges you when your last reading gets old (after ${defaults.missingReadingDays} days by default). " +
                            "You can change that under Profile → Notifications → Preferences.",
                ),
                FaqItem(
                    "Does WattWise work with postpaid meters?",
                    "Not fully yet. The countdown, insights and alerts are built for prepaid meters, where your units count down.\n\n" +
                            "If you chose postpaid, you can still keep your purchase and reading history, your appliances and your household details.",
                ),
            ),
        ),
        FaqSection(
            title = "Your numbers",
            items = listOf(
                FaqItem(
                    "Why does my “days remaining” keep changing?",
                    "It's recalculated whenever you add a reading or a purchase, and as time passes (your estimated units go down through the day).\n\n" +
                            "It's also based on your average use over the last 30 days, so if you start using more or less electricity, the number moves with you.",
                ),
                FaqItem(
                    "What does “confidence” mean?",
                    "It tells you how much to trust the estimate. It's higher when WattWise has more days of readings, your usage is steady, and your last reading is recent.\n\n" +
                            "Tap “Why this estimate?” on the countdown card on the home screen to see the reasons for your own number.",
                ),
                FaqItem(
                    "Why does a reading show a warning in History?",
                    "A warning means that reading is higher than the one before it, and no purchase explains the difference. " +
                            "Electricity can't go up by itself, so WattWise ignores that stretch rather than let it distort your forecast.\n\n" +
                            "To fix it, check that reading (and the one before it) under Profile → Purchases and readings, or add a purchase you forgot to log.",
                ),
                FaqItem(
                    "Why isn't there a countdown on my home screen?",
                    "WattWise needs at least two meter readings, taken some time apart, to learn how fast you use electricity.\n\n" +
                            "Until then, if you've added appliances, it shows a rough estimate from those instead, clearly labelled and with low confidence. " +
                            "Tap “Add a meter reading” on the home screen to get started.",
                ),
                FaqItem(
                    "Why is the cost per kWh different from the rate I typed in?",
                    "When you have purchases from the last 90 days, WattWise uses what you actually paid per kWh. That includes VAT and any fixed charges, so it can be higher than the advertised rate.\n\n" +
                            "When there are no recent purchases, it uses the rate you typed in. You can see both under Profile → Tariff and provider.",
                ),
            ),
        ),
        FaqSection(
            title = "Alerts and the widget",
            items = listOf(
                FaqItem(
                    "Why didn't I get an alert?",
                    "WattWise only speaks up when it's worth it. Alerts come when your units are getting low (under ${defaults.lowDaysThreshold} days by default), " +
                            "as an early heads-up (under 7 days), when a day's usage was unusually high, when it's about the time you usually top up, or when your last reading is old.\n\n" +
                            "A few reasons you might not see one: it's between $quietStart and $quietEnd (quiet hours, so anything due waits until morning), " +
                            "that kind of alert is switched off, notifications are off for WattWise in your phone's settings, or there isn't enough reading history yet. " +
                            "Low and run-out alerts are never based on appliance guesses.\n\n" +
                            "You can switch each kind on or off under Profile → Notifications → Preferences.",
                ),
                FaqItem(
                    "How do I add the home-screen widget?",
                    "Press and hold an empty spot on your home screen, choose Widgets, then find “WattWise electricity”. It comes in a small size and a wider one.\n\n" +
                            "It refreshes about every 30 minutes and whenever you leave the app, and it always shows when it was last updated.",
                ),
            ),
        ),
        FaqSection(
            title = "Your data",
            items = listOf(
                FaqItem(
                    "Is my data private?",
                    "Yes. Your readings, purchases and settings are stored only on your phone. WattWise doesn't need an account or an internet connection, and nothing is sent anywhere.\n\n" +
                            "Backups are files you choose where to save.",
                ),
                FaqItem(
                    "How do I move to a new phone?",
                    "On your old phone, go to Profile → Backup and data and save a backup. Copy the file to your new phone, install WattWise and finish the quick setup, " +
                            "then use “Restore from a backup” on the same screen.",
                ),
                FaqItem(
                    "I made a mistake. How do I fix it?",
                    "Go to Profile → Purchases and readings. Tap the pencil to edit an entry, or the bin to delete it (you get a few seconds to Undo).\n\n" +
                            "You can edit your appliances from the Appliances tab, and your household and rate from the Profile tab.",
                ),
            ),
        ),
    )
}