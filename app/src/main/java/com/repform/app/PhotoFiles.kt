package com.repform.app

import java.io.File
import java.util.Base64
import java.util.UUID

private const val JPEG="data:image/jpeg;base64,"
private const val LOCAL="private-jpeg:"
private val fileName=Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.jpg")

// Only the serial writer calls this class. Immutable new files are durable
// before the atomic index is replaced. Retire old files only after commit.
internal class PhotoFiles(private val root:File){
    private val ids=java.util.IdentityHashMap<String,String>()
    private var referenced=emptySet<String>()
    private var previous:Set<String>?=null
    private fun file(id:String):File{
        require(fileName.matches(id))
        return File(root,id)
    }
    fun read(json:String):Store{
        val s=gson.fromJson(json,Store::class.java)
        val decoded=mutableMapOf<String,String>()
        s.pics.replaceAll {pic->
            if(!pic.data.startsWith(LOCAL))pic else {
                val id=pic.data.removePrefix(LOCAL)
                val value=runCatching {decoded.getOrPut(id){
                    val bytes=file(id).readBytes()
                    check(bytes.size>=3 && bytes[0]==(-1).toByte() && bytes[1]==(-40).toByte())
                    JPEG+Base64.getEncoder().encodeToString(bytes)
                }
                }.getOrElse {return@replaceAll pic}
                ids[value]=id
                pic.copy(data=value)
            }
        }
        return s
    }
    private fun idFor(value:String):String{
        if(value.startsWith(LOCAL))return value.removePrefix(LOCAL).also {file(it)}
        ids[value]?.let {return it}
        require(value.startsWith(JPEG))
        val bytes=Base64.getDecoder().decode(value.removePrefix(JPEG))
        check(root.isDirectory || root.mkdirs())
        val name=UUID.randomUUID().toString()+".jpg"
        val path=file(name)
        check(path.createNewFile())
        path.outputStream().use {out->out.write(bytes);out.fd.sync()}
        check(path.readBytes().contentEquals(bytes))
        ids[value]=name
        return name
    }
    fun index(snapshot:SaveSnapshot):String{
        val photos=snapshot.photos.map {it.copy(data=LOCAL+idFor(it.data))}
        referenced=photos.mapTo(mutableSetOf()){it.data.removePrefix(LOCAL)}
        return snapshot.state.dropLast(1)+",\"pics\":"+gson.toJson(photos)+"}"
    }
    fun committed(){
        if(referenced==previous)return
        previous=referenced
        ids.entries.removeIf {it.value !in referenced}
        root.listFiles()?.filter {it.isFile && fileName.matches(it.name) && it.name !in referenced}?.forEach {it.delete()}
    }
}
