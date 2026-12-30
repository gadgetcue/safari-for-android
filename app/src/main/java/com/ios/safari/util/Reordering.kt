package com.ios.safari.util

/** [list] with the item [id] swapped with the next one up (-1) or down (1) among those [alongside] it. */
fun <T> swapWithin(list: List<T>, id: String, by: Int, key: (T) -> String, alongside: (T) -> Boolean): List<T> {
    val places = list.indices.filter { alongside(list[it]) }
    val at = places.indexOfFirst { key(list[it]) == id }
    val other = at + by
    if (at < 0 || other < 0 || other >= places.size) return list
    return list.toMutableList().apply { java.util.Collections.swap(this, places[at], places[other]) }
}

/** [list] with the item [id] moved to where [targetId] is, everything between shifting along. */
fun <T> moveTo(list: List<T>, id: String, targetId: String, key: (T) -> String): List<T> {
    val from = list.indexOfFirst { key(it) == id }
    val to = list.indexOfFirst { key(it) == targetId }
    if (from < 0 || to < 0 || from == to) return list
    return list.toMutableList().apply { add(to, removeAt(from)) }
}
