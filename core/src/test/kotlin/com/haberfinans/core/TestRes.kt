package com.haberfinans.core

object TestRes {
    fun read(name: String): String = requireNotNull(javaClass.classLoader.getResource(name)) { name }.readText()
}
