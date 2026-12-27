package com.ios.safari.util

object FileTypes {
    /**
     * A page's `accept` list as MIME types for the file picker. It can name extensions (".pdf") as well
     * as types, and may come as one comma separated string. Empty means any file.
     */
    fun accepted(accept: Array<String>, mimeForExtension: (String) -> String?): List<String> {
        val types = accept.flatMap { it.split(',') }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            .map { if ('/' in it) it else mimeForExtension(it.removePrefix(".")) }
        // One unknown kind of file means the picker cannot be narrowed without hiding it
        return if (types.any { it == null }) emptyList() else types.filterNotNull().distinct()
    }
}
