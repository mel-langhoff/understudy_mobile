package art.understudyitstechnically.mobile

object Stencil {
    fun tone(r: Int, g: Int, b: Int, threshold: Int, invert: Boolean): Int {
        val gray = (299*r + 587*g + 114*b)/1000
        val value = if (gray >= threshold) 255 else 0
        return if (invert) 255-value else value
    }
}
