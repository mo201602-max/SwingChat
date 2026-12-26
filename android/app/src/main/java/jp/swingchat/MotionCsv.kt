package jp.swingchat

internal data class MotionRow(val time: Long, val gyro: Boolean, val x: Float, val y: Float, val z: Float)

internal fun motionCsv(rows: List<MotionRow>, style: String): String {
    require(rows.isNotEmpty())
    val ordered = rows.sortedBy { it.time }
    val origin = ordered.first().time
    var previous: Reading? = null
    var velocity = 0.0
    var position = 0.0
    var segment = 0
    return buildString {
        appendLine("style,elapsed_ns,sensor,x_m_s2,y_m_s2,z_m_s2,magnitude_m_s2,gx_rad_s,gy_rad_s,gz_rad_s,segment,vx_est_m_s,dx_est_m")
        for (row in ordered) {
            append(style).append(',').append(row.time-origin).append(',')
            if (row.gyro) {
                appendLine("gyro,,,,,${row.x},${row.y},${row.z},,,")
                continue
            }
            val current = Reading(row.time,row.x,row.y,row.z)
            val last = previous
            if (last == null || current.time-last.time !in 1L..150_000_000L) {
                segment++
                velocity = 0.0
                position = 0.0
            } else {
                val dt = (current.time-last.time)*1e-9
                val next = velocity + (last.x.toDouble()+current.x)*dt*.5
                position += (velocity+next)*dt*.5
                velocity = next
            }
            appendLine("linear,${row.x},${row.y},${row.z},${current.magnitude},,,,$segment,$velocity,$position")
            previous = current
        }
    }
}
