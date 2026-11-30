package com.wattwise.onboarding.setup

data class Municipality(
    val name: String,
    val province: String,
    val defaultProvider: String,     // Who most likely supplies the area (the user confirms next)
    val aliases: List<String> = emptyList(),   // Town names people actually search for
)

object SouthAfricaData {

    // Small helper so the list below stays readable.
    private fun m(name: String, province: String, vararg aliases: String, provider: String = name) =
        Municipality(name, province, provider, aliases.toList())

    // STARTER LIST. Add more entries here any time; nothing else needs to change.
    val municipalities: List<Municipality> = listOf(
        m("City of Johannesburg", "Gauteng", "joburg", "jozi", provider = "City Power"),
        m("City of Tshwane", "Gauteng", "pretoria"),
        m("City of Ekurhuleni", "Gauteng", "germiston", "benoni", "boksburg", "kempton park"),
        m("Emfuleni", "Gauteng", "vereeniging", "vanderbijlpark"),
        m("Mogale City", "Gauteng", "krugersdorp"),
        m("City of Cape Town", "Western Cape", "cpt"),
        m("Stellenbosch", "Western Cape"),
        m("Drakenstein", "Western Cape", "paarl"),
        m("George", "Western Cape"),
        m("eThekwini", "KwaZulu-Natal", "durban"),
        m("Msunduzi", "KwaZulu-Natal", "pietermaritzburg", "pmb"),
        m("uMhlathuze", "KwaZulu-Natal", "richards bay", "empangeni"),
        m("Newcastle", "KwaZulu-Natal"),
        m("Nelson Mandela Bay", "Eastern Cape", "gqeberha", "port elizabeth", "pe"),
        m("Buffalo City", "Eastern Cape", "east london"),
        m("Mangaung", "Free State", "bloemfontein"),
        m("Matjhabeng", "Free State", "welkom"),
        m("Polokwane", "Limpopo", "pietersburg"),
        m("Mbombela", "Mpumalanga", "nelspruit"),
        m("Emalahleni", "Mpumalanga", "witbank"),
        m("Rustenburg", "North West"),
        m("Madibeng", "North West", "brits"),
        m("JB Marks", "North West", "potchefstroom"),
        m("Sol Plaatje", "Northern Cape", "kimberley"),
        m("Dawid Kruiper", "Northern Cape", "upington"),
    ).sortedBy { it.name.removePrefix("City of ").lowercase() }   // "City of Cape Town" sorts under C

    // A blank query returns everything. Otherwise match on name, province, or town alias.
    fun search(query: String): List<Municipality> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return municipalities
        return municipalities.filter { m ->
            m.name.lowercase().contains(q) ||
                    m.province.lowercase().contains(q) ||
                    m.aliases.any { it.startsWith(q) }
        }
    }

    // For favourites/recents: a custom name the user typed isn't in our list,
    // so we wrap it in a Municipality on the fly.
    fun findOrCustom(name: String): Municipality =
        municipalities.firstOrNull { it.name == name } ?: Municipality(name, "Added by you", name)
}