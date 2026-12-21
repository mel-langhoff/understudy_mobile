package art.understudyitstechnically.mobile

import org.json.JSONArray
import org.json.JSONObject

data class WallSettings(
    val panes:Int=10, val groups:Boolean=false, val reverse:Boolean=false,
    val moves:List<PaneEdit> = emptyList()
){
    init {
        require(panes in 2..10 && moves.size<=100)
        require(moves.all{it.source<=panes && it.target<=panes})
    }
    fun json():JSONObject {
        val list=JSONArray()
        moves.forEach { m ->
            if(m.tool==PaneEdit.Tool.BOX){
                list.put(JSONArray().put(m.left).put(m.top).put(m.right).put(m.bottom).put(m.source).put(m.target))
            }else{
                val coords=JSONArray()
                m.points().forEach{coords.put(it)}
                list.put(JSONArray().put(m.tool.name).put(m.source).put(m.target).put(coords))
            }
        }
        return JSONObject().put("panes",panes).put("groups",groups).put("reverse",reverse).put("moves",list)
    }
    companion object {
        fun read(value:JSONObject?):WallSettings {
            if(value==null)return WallSettings()
            val list=value.getJSONArray("moves")
            require(list.length()<=100)
            val moves=List(list.length()){ i ->
                val m=list.getJSONArray(i)
                if(m.length()==6){
                    PaneEdit(m.getInt(0),m.getInt(1),m.getInt(2),m.getInt(3),m.getInt(4),m.getInt(5))
                }else{
                    require(m.length()==4)
                    val coords=m.getJSONArray(3)
                    require(coords.length()<=256)
                    PaneEdit(PaneEdit.Tool.valueOf(m.getString(0)),IntArray(coords.length()){coords.getInt(it)},m.getInt(1),m.getInt(2))
                }
            }
            return WallSettings(value.getInt("panes"),value.getBoolean("groups"),value.getBoolean("reverse"),moves)
        }
    }
}
