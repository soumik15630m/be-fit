package com.repform.app

import androidx.compose.runtime.*

data class Batch(val ingredients:List<Meal>,val grams:Double,val portions:Int,val baseline:Double)
internal var sourcedFoods:List<Food> = emptyList()
internal fun Food.origin():String{
    val code=sourcedFoods.firstOrNull {it.take(5)==this}?.last()?.toString()?:return "Original Repform estimate"
    return if(code.startsWith("INDB"))"Indian Nutrient Databank · Anuvaad 2024.11 · $code"
        else "USDA FoodData Central · SR Legacy · $code"
}
data class Portion(val name:String,val grams:Double)
internal val preparations=listOf("Unspecified","Raw","Dry","Soaked","Cooked","Drained","As packaged")
data class FoodLabel(val grams:Double,val values:List<Double>,val state:String,val extra:Map<String,Double>?=null){
    fun valid()=extra.validExtras() && state in preparations && validLabel(values,grams)
    fun text()=state+" · label per "+grams.fmt()+" g\n"+values.mapIndexed {i,n->n.fmt()+nutrientUnits[i]}.joinToString(" · ")
}
internal fun Store.foodTitle(f:Food):String{
    val stage=labels[f.title]?.state?:return f.title
    return if(stage=="Unspecified")f.title else "$stage · ${f.title}"
}
private val names=listOf("Rice bhat chawal bhaat ভাত चावल","Roti chapati chapathi phulka রুটি रोटी",
    "Dal daal lentil ডাল दाल","Chickpeas chhole chole kabuli","Curd yogurt yoghurt dahi doi দই",
    "Banana kela kola কলা","Milk doodh dudh দুধ","Egg anda dim ডিম","Rohu rui রুই","Potato aloo alu আলু",
    "Aloo potato আলু आलू","Methi fenugreek মেথি मेथी","Palak spinach পালং पालक","Naan nan नान নান",
    "Masala dosa ধোসা डोसा","Mango aam আম आम","Matar peas মটর मटर","Dhokla ঢোকলা ढोकला",
    "Paneer panir cottage","Soya soy nutrela","Khichdi khichuri kichadi","Chana gram","Rajma kidney","Peanuts groundnut badam")
private fun String.searchKey()=lowercase().replace(Regex("[ ,._-]"),"")
internal fun Food.matchesFood(q:String):Boolean{
    val key=title.searchKey()
    val alias=(names.filter {key.startsWith(it.substringBefore(' ').lowercase())}+foodNames[title].orEmpty()).joinToString(" ")
    return q.trim().split(' ').all {word->word.searchKey() in key || alias.contains(word,true)}
}
internal fun Store.servings()=days.toSortedMap().values.flatMap {it.meals}.asReversed().filterNot {it.quick}
internal fun Store.suggestions(meal:String):List<Food>{
    val rows=servings().filter {it.meal.equals(meal,true)}
    val count=rows.groupingBy {it.food.title}.eachCount()
    return rows.distinctBy {it.food.title}.sortedByDescending {count[it.food.title]}.map {x->
        recipes.firstOrNull {it.title==x.food.title}?:x.food
    }
}
internal fun validLabel(v:List<Double>,g:Double)=v.size==4 && g in 1.0..10000.0 &&
    v[0] in 0.0..(9*g) && v.drop(1).all {it in 0.0..g} && v.drop(1).sum()<=g+.001
internal fun Store.updateFood(index:Int,food:Food,history:Boolean){
    if(index<0){recipes.add(food);return}
    val old=recipes[index]
    if(history)for(d in days.values)d.meals.replaceAll {x->if(!x.quick && x.food==old)x.copy(food=food) else x}
    if(old.title!=food.title){
        if(favoriteFoods.remove(old.title))favoriteFoods.add(food.title)
        barcodes.replaceAll {_,name->if(name==old.title)food.title else name}
        labels.remove(old.title)?.let {labels[food.title]=it}
        units.remove(old.title)?.let {units[food.title]=it}
        batches.remove(old.title)?.let {batches[food.title]=it}
    }
    recipes[index]=food
}
internal fun Store.uniqueFood(label:String,index:Int)=label.isNotBlank() && label.length<=100 &&
    foods.none {it.title.equals(label,true)} && recipes.indices.none {it!=index && recipes[it].title.equals(label,true)}

fun MainActivity.newFood(index:Int=-1,duplicate:Boolean=false,scan:LabelScan?=null){
    val old=s.recipes.getOrNull(index)
    val dest=if(duplicate)-1 else index
    open(if(duplicate)"Duplicate food" else "Custom food"){
        var name by remember {mutableStateOf(old?.title.orEmpty()+if(duplicate)" copy" else "")}
        var history by remember {mutableStateOf(false)}
        val label=old?.let {s.labels[it.title]}
        var size by remember {mutableStateOf(scan?.size?:label?.grams?.toString()?:"100")}
        var state by remember {mutableStateOf(label?.state?:"Unspecified")}
        Choice("Preparation",state,preparations){state=it}
        if(label!=null)Note("Original · "+label.text())
        val values=remember { (1..4).map {scan?.values?.get(it-1)?:label?.values?.get(it-1)?.toString()?:old?.n(it)?.fmt().orEmpty()}.toMutableStateList() }
        val prior=if(dest>=0)s.barcodes.entries.firstOrNull {it.value==old?.title}?.key else null
        var code by remember {mutableStateOf(scan?.code?:prior.orEmpty())}
        var checked by remember {mutableStateOf(false)}
        if(scan!=null){
            Note("Review every field against the printed label. Check grams, kcal and which column is per serving. Do not enter ml as grams.")
            Note(scan.raw.ifBlank {"No readable panel. Enter the details manually."})
        }
        val codeOk=code.isEmpty() || validProductCode(code) && (code==prior || code !in s.barcodes)
        Input("Product barcode · optional",code,issue=if(codeOk)null else "Use a valid, unassigned EAN, UPC-A or GTIN"){code=it.trim()}
        Input("Food name",name,issue=if(s.uniqueFood(name.trim(),dest))null else "Enter a unique food name"){name=it}
        Input("Label serving (g)",size,true,next=true,issue=size.amount(1.0,10000.0)){size=it}
        Note("Enter the numbers for the label serving. For a per-100-g label leave 100 above.")
        listOf("Calories (kcal)","Protein (g)","Carbs (g)","Fat (g)").forEachIndexed {i,n->Input(n,values[i],true,issue=values[i].amount(0.0,(size.toDoubleOrNull()?:0.0)*(if(i==0)9 else 1))){values[i]=it};Gap(8)}
        val more=remember {additionalNutrients.map {label?.extra?.get(it)?.toString().orEmpty()}.toMutableStateList()}
        var expanded by remember {mutableStateOf(false)}
        Link("Additional nutrients · optional"){expanded=!expanded}
        if(expanded){
            Note("Use label amounts per serving. A blank stays unknown.")
            additionalNutrients.forEachIndexed {i,key->Input(key,more[i],true,issue=more[i].amount(0.0,999999.999,true)){more[i]=it}}
        }
        val extra=additionalNutrients.mapIndexedNotNull {i,key->more[i].toDoubleOrNull()?.let {key to it}}.toMap()
        val g=size.toDoubleOrNull()?:0.0
        val v=values.map {it.toDoubleOrNull()?:-1.0}
        val valid=validLabel(v,g) && more.all {it.amount(0.0,999999.999,true)==null}
        val unique=s.uniqueFood(name.trim(),dest)
        if(!unique)Note("Choose a unique name, including the preparation if relevant.")
        if(!valid)Note("Check all four values. The macros cannot exceed the serving weight. Check the calories and serving units.")
        else Note("Per 100 g · "+v.mapIndexed {i,n->(100*n/g).fmt()+nutrientUnits[i]}.joinToString(" · "))
        if(g!=100.0)Note("Check that these are serving values. They will be converted to 100 g.")
        if(dest>=0)Tick("Also correct matching historical servings",history){history=it}
        if(scan!=null)Tick("I checked the serving size and values",checked){checked=it}
        Wide("Save food",enabled=valid && unique && codeOk && (scan==null || checked)){
            if(prior!=null)s.barcodes.remove(prior)
            if(code.isNotBlank())s.barcodes[code]=name.trim()
            s.updateFood(dest,listOf(name.trim())+v.map {100*it/g},history)
            val updated=FoodLabel(g,v,state,extra)
            s.labels[name.trim()]=updated
            if(history && old!=null)for(day in s.days.values)day.meals.replaceAll {
                if(!it.quick && it.food==s.recipes[dest])it.copy(extra=updated.extrasPer100()) else it
            }
            save();close()
        }
    }
}

internal val household=listOf("Roti","Katori","Glass","Scoop","Egg","Piece","Serving")
@Composable internal fun ServingSize(f:Food,current:String,change:(String)->Unit){
    val c=app
    val s=c.s
    val batch=s.batches[f.title]
    val saved=s.units[f.title]
    val portion=saved?:batch?.let {Portion("Serving",it.grams/it.portions)}
    var count by remember {mutableStateOf("1")}
    var expanded by remember {mutableStateOf(false)}
    if(portion!=null){
        Detail("One "+portion.name.lowercase(),portion.grams.fmt()+" g")
        Input("Number of portions",count,true){count=it;change(((it.toDoubleOrNull()?:0.0)*portion.grams).fmt())}
        Link("Use one "+portion.name.lowercase()){count="1";change(portion.grams.fmt())}
    }
    Link(if(expanded)"Hide portion settings" else "Set household portion"){expanded=!expanded}
    if(expanded){
        var unit by remember {mutableStateOf(portion?.name?:"Serving")}
        var grams by remember {mutableStateOf(portion?.grams?.fmt()?:current)}
        Choice("Unit",unit,household){unit=it}
        Input("Weight of one unit (g)",grams,true,issue=grams.amount(1.0,10000.0)){grams=it}
        Wide("Save portion for this food",enabled=(grams.toDoubleOrNull()?:0.0) in 1.0..10000.0){
            s.units[f.title]=Portion(unit,grams.toDouble());c.save();count="1";change(grams);expanded=false
        }
    }
}

internal fun Store.remaining(f:Food,b:Batch)=
    (b.grams-(servings().filter {it.food.title==f.title}.sumOf {it.g}-b.baseline).coerceAtLeast(0.0)).coerceAtLeast(0.0)
internal fun Store.batchFood(title:String,rows:List<Meal>,g:Double):Food=
    listOf(title)+(1..4).map {i->rows.sumOf {it.food.n(i)*it.g}/g}

fun MainActivity.recipe(index:Int=-1,duplicate:Boolean=false){
    val old=s.recipes.getOrNull(index)
    val saved=old?.let {s.batches[it.title]}
    val dest=if(duplicate)-1 else index
    val r=Recipe()
    if(saved!=null){
        r.ingredients.addAll(saved.ingredients);r.weight=saved.grams.fmt()
        r.name=old.title+if(duplicate)" copy" else ""
    }
    var portions by mutableStateOf((saved?.portions?:1).toString())
    var reset by mutableStateOf(false)
    var history by mutableStateOf(false)
    open("Build recipe"){
        r.ingredients.forEachIndexed {i,x->
            Entry("Apple",x.food.title,x.g.fmt()+" g","Pencil",i==0){
                open(x.food.title){
                    var grams by remember {mutableStateOf(x.g.fmt())}
                    Input("Weight (g)",grams,true,issue=grams.amount(1.0,10000.0)){grams=it}
                    Wide("Update ingredient",enabled=(grams.toDoubleOrNull()?:0.0) in 1.0..10000.0){
                        r.ingredients[i]=x.copy(g=grams.toDouble());back()
                    }
                    Link("Remove ingredient"){r.ingredients.removeAt(i);back()}
                }
            }
        }
        Wide("Add ingredient","Plus",false){chooseFood(r)}
        if(r.ingredients.isNotEmpty()){
            Input("Recipe name",r.name){r.name=it}
            Input("Finished yield (g)",r.weight,true,next=true,issue=r.weight.amount(1.0,50000.0)){r.weight=it}
            Link("Use sum of ingredient weights"){r.recalculate()}
            Input("Number of servings",portions,true,issue=portions.whole(1,1000)){portions=it}
            val name=r.name.trim()
            val g=r.weight.toDoubleOrNull()?:0.0
            val n=portions.toIntOrNull()?:0
            val valid=s.uniqueFood(name,dest) && g in 1.0..50000.0 && n in 1..1000 && g/n in 1.0..10000.0
            val f=if(valid)s.batchFood(name,r.ingredients,g) else emptyList()
            val ok=valid && validLabel((1..4).map {f.n(it)},100.0)
            if(ok)Note("One serving · ${(g/n).fmt()} g · ${(f.n(1)*g/n/100).fmt()} kcal")
            else Note("Check the unique name, servings and finished weight. Include cooking water in the yield and any oil, milk or sauces in the ingredients.")
            if(dest>=0){
                Tick("Also correct matching historical servings",history){history=it}
                Tick("Start a fresh batch",reset){reset=it}
            }
            Wide("Save recipe",enabled=ok){
                val prior=if(dest<0 || reset)s.servings().filter {it.food.title==name}.sumOf {it.g} else saved?.baseline?:0.0
                s.updateFood(dest,f,history)
                s.batches[name]=Batch(r.ingredients.toList(),g,n,prior)
                save();close()
            }
        }
    }
}
