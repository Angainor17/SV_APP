package com.github.axet.bookreader.widgets

import java.util.TreeMap
import org.geometerplus.zlibrary.core.options.Config
import org.geometerplus.zlibrary.core.options.StringPair
import org.geometerplus.zlibrary.core.options.ZLOption

class ConfigShadow : Config() {
    val map: MutableMap<String, String> = TreeMap()

    fun setValue(opt: ZLOption, i: Int) {
        apply(opt)
        setValue(opt.id, i.toString())
    }

    fun setValue(opt: ZLOption, b: Boolean) {
        apply(opt)
        setValue(opt.id, b.toString())
    }

    fun setValue(opt: ZLOption, v: Enum<*>) {
        apply(opt)
        setValue(opt.id, v.toString())
    }

    fun setValue(opt: ZLOption, v: String) {
        apply(opt)
        setValue(opt.id, v)
    }

    fun apply(opt: ZLOption) {
        opt.config = object : ZLOption.ConfigInstance() {
            override fun Instance(): Config = this@ConfigShadow
        }
    }

    override fun getValue(id: StringPair, defaultValue: String): String {
        val v = map[id.group + ":" + id.name]
        if (v != null)
            return v
        return super.getValue(id, defaultValue)
    }

    override fun setValue(id: StringPair, value: String) {
        map[id.group + ":" + id.name] = value
    }

    override fun unsetValue(id: StringPair) {
        map.remove(id.group + ":" + id.name)
    }

    override fun setValueInternal(group: String, name: String, value: String) {
    }

    override fun unsetValueInternal(group: String, name: String) {
    }

    override fun requestAllValuesForGroupInternal(group: String): Map<String, String>? = null

    override fun isInitialized(): Boolean = true

    override fun runOnConnect(runnable: Runnable) {
    }

    override fun listGroups(): List<String>? = null

    override fun listNames(group: String): List<String>? = null

    override fun removeGroup(name: String) {
    }

    override fun getSpecialBooleanValue(name: String, defaultValue: Boolean): Boolean = false

    override fun setSpecialBooleanValue(name: String, value: Boolean) {
    }

    override fun getSpecialStringValue(name: String, defaultValue: String): String? = null

    override fun setSpecialStringValue(name: String, value: String) {
    }

    override fun getValueInternal(group: String, name: String): String {
        throw Config.NotAvailableException("default")
    }
}
