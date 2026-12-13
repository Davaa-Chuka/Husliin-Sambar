package mn.husliinsambar.app

import android.app.*
import android.content.*
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

class MainActivity : Activity() {
    data class Wish(val id: Long, val title: String, val category: String, val timeline: String, val feeling: String, val done: Boolean, val imageUris: List<String> = emptyList(), val goal: String = "", val plan: String = "", val nextAction: String = "", val gratitude: String = "", val actionSteps: List<String> = emptyList(), val completedSteps: List<Int> = emptyList())
    private val prefs by lazy { getSharedPreferences("wishboard", MODE_PRIVATE) }
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private lateinit var primaryActionsRow: LinearLayout
    private lateinit var backupRow: LinearLayout
    private var tab = 0
    // Keep credentials in memory only, bound to the server selected by the user.
    private var chatSessionEndpoint = ""
    private var chatSessionToken = ""
    private val navigationButtons = mutableListOf<Pair<Int, Button>>()
    private var filter = "Бүгд"
    private var declarationDraft = ""
    private var editingImageUris = mutableListOf<String>()
    private var imageStatusView: TextView? = null
    private var imagePreviewContainer: LinearLayout? = null
    private val imagePickerRequest = 4102
    private val faceProfilePerson2Request = 5202
    private val faceProfilePerson3Request = 5203
    private val faceEditBaseImageRequest = 6101
    private val readLessons get() = prefs.getStringSet("read_lessons", emptySet()) ?: emptySet()
    private val lessons = listOf(
        "Тодорхой хүсэл бичих" to "Хүсэл гэдэг ерөнхий мөрөөдөл биш, өөрт тань утга учиртай тодорхой зорилго юм. Юуг хүсэж байгаагаа нэг өгүүлбэрээр, эерэг бөгөөд ойлгомжтой бич. Өөрийн хянаж чадах зүйлд төвлөр.",
        "Яагаад гэдгээ олох" to "Хүсэл бүрийн цаана шалтгаан байдаг. Энэ хүсэл биелбэл амьдралд тань юу өөрчлөгдөхийг бич. Шалтгаан тань үнэт зүйлтэй нийцэж байвал тууштай байх хүч нэмэгдэнэ.",
        "Мэдрэмжээ төсөөлөх" to "Зорилго биелсэн үеийн мэдрэмжээ тайван төсөөл. Баяр, талархал, амар амгалан гэх мэт мэдрэмжээ нэрлэ. Төсөөлөл нь бодит алхмыг орлохгүй, харин чиглэлээ санахад тусална.",
        "Өөртөө итгэх" to "Өөртөө итгэх итгэл жижиг амлалтаа биелүүлэхээс эхэлдэг. Өдөр бүр хийж чадах нэг жижиг алхам сонгоод хэрэгжүүл. Алдаа гарвал өөрийгөө буруутгахын оронд сургамж ав.",
        "Хязгаарлах бодлоо таних" to "Би чадахгүй, оройтсон гэх бодол төрөхөд түүнийг баримт гэж бүү хүлээж ав. Ямар нотолгоо байгааг асууж, илүү бодитой хувилбараар соль.",
        "Зорилгоо хэмжигдэхүйц болгох" to "Хэзээ, хэр их, ямар үр дүн гаргахыг тодорхойл. Хэмжигдэхүйц зорилго ахиц дэвшлээ шалгах боломж өгнө. Хэт том зорилгыг жижиг хэсэгт хуваа.",
        "Төлөвлөгөө гаргах" to "Зорилгод хүрэх 3–5 гол алхмыг дарааллаар нь бич. Алхам бүрт хугацаа болон шаардлагатай нөөцөө тэмдэглэ. Төлөвлөгөө төгс байх албагүй, хэрэгжиж сайжирч болно.",
        "Өдөр тутмын дадал" to "Өдөр бүрийн богино үйлдэл урт хугацаанд үр дүн бий болгодог. Өөрт тохирох цагт 10–20 минут зарцуулж, хийсэн эсэхээ тэмдэглэ.",
        "Талархлыг дадал болгох" to "Өдөрт өөрт байгаа гурван сайн зүйлийг анзаар. Талархал нь бодит бэрхшээлийг үгүйсгэх биш, амьдралын эерэг талыг мөн харах дадал юм.",
        "Саад бэрхшээлийг даван туулах" to "Саад гарвал зорилгоо шууд орхих хэрэггүй. Юу саад болж байгааг тодорхойлж, хянаж чадах нэг шийдэл сонго. Шаардлагатай бол хугацаа, арга барилаа өөрчил.",
        "Орчноо бэлдэх" to "Зорилгод тань туслах орчин бүрдүүл. Хэрэгтэй зүйлээ ойр байлгаж, анхаарал сарниулагчийг багасга. Танд урам өгдөг хүмүүстэй туршлагаа хуваалц.",
        "Цаг ба анхаарлаа удирдах" to "Хамгийн чухал нэг ажлаа өдөр бүр эхэлж хий. Том ажлыг богино хугацааны хэсгүүдэд хувааж, амралтаа төлөвлө. Бүхнийг зэрэг хийх гэж бүү яар.",
        "Ахиц дэвшлээ үнэлэх" to "Долоо хоног бүр юу хийснээ, юу сурсан, юуг өөрчлөхөө тэмдэглэ. Зөвхөн эцсийн үр дүнг бус туулсан замын ахицыг ч үнэл.",
        "Уян хатан байх" to "Нөхцөл байдал өөрчлөгдвөл зорилгод хүрэх арга замаа шинэчил. Арга барилаа өөрчлөх нь хүсэл мөрөөдлөөсөө буцаж байгаа хэрэг биш.",
        "Өөрийгөө урамшуулах" to "Жижиг амжилтаа тэмдэглэ. Өөртөө тохирсон эрүүл урамшуулал өгч, амралт болон эрч хүчээ хамгаал. Бусадтай бус, өмнөх өөртэйгөө харьцуул.",
        "Үйлдлээ эхлүүлэх" to "Төгс мөчийг хүлээх хэрэггүй. Өнөөдөр 5 минутын дотор хийж болох эхний алхмаа сонгоод хий. Хүсэл бодит болох эхлэл нь тогтмол үйлдэл юм."
    )
    private val lessonDetails = listOf(
        "Хүсэл бол ерөнхий мөрөөдөл биш, өөрийн үнэт зүйлтэй холбоотой тодорхой үр дүн юм. Нэг хүсэлд нэг гол үр дүн сонго. Өөрийн хянаж чадах үйлдлээ ялгаж бич.\\n\\nАлхам: 1) Юуг хүсэж байгаагаа нэг өгүүлбэрээр бич. 2) Яагаад чухлыг нь тайлбарла. 3) Ямар бодит өөрчлөлт гарахыг тодорхойл.\\n\\nДасгал: “Би ______ хугацаанд ______ үр дүнд хүрэхийн тулд ______ үйлдлийг хийнэ.”",
        "Шалтгаан нь хүнд хэцүү үед зорилгоо санахад тусалдаг. Өөрөөсөө “Яагаад энэ надад чухал вэ?”, “Энэ биелбэл хэнд, юунд сайн нөлөөтэй вэ?” гэж асуу. Бусдын хүлээлтээр бус өөрийн үнэт зүйлээр шалга.\\n\\nДасгал: Яагаад гэдэг асуултад 5 удаа дараалан хариулж, хамгийн гүн шалтгаанаа ол.",
        "Зорилго биелсэн үеийн дүр зургийг тайван төсөөл. Хаана байгаа, юу өөрчлөгдсөн, ямар мэдрэмж төрж байгааг нэрлэ. Дараа нь өнөөдрийн бодит алхамтай холбож бич. Төсөөлөл дангаараа үр дүнг батлахгүй.\\n\\nДасгал: 2 минут төсөөлөөд, дараа нь өнөөдөр хийх нэг үйлдлээ бич.",
        "Өөртөө итгэх итгэл нь жижиг амлалтаа биелүүлж хуримтлуулсан нотолгооноос ургана. Хэт том амлалт өгөхөөс илүү биелүүлж чадах жижиг алхам сонго. Алдаа гарвал өөрийгөө буруутгалгүй, юуг өөрчлөхөө ол.\\n\\nДасгал: 7 өдөр дараалан өдөр бүр 5–15 минут хийх нэг үйлдэл сонго.",
        "“Би чадахгүй” гэх бодлыг баримт гэж шууд хүлээж авах хэрэггүй. Бодол, мэдрэмж, баримтыг тусад нь хар. Өөрөөсөө эсрэг нотолгоо болон илүү бодитой тайлбарыг асуу.\\n\\nДасгал: Хязгаарласан бодлоо бичээд “Үүнийг батлах баримт юу вэ? Өөр ямар тайлбар байж болох вэ?” гэж хариул.",
        "Хэмжигдэхүйц зорилго ахицаа шалгахад тусалдаг. SMART зарчимд тодорхой, хэмжиж болох, хүрч болох, ач холбогдолтой, хугацаатай байдлыг ашиглана. Хугацааг бодит боломждоо тааруулж, том зорилгыг үе шат болго.\\n\\nДасгал: Тоо, шалгуур, хугацаа оруулсан нэг өгүүлбэр болгон зорилгоо дахин бич.",
        "Төлөвлөгөөг 3–5 гол алхамд хуваа. Алхам бүрт хэзээ, хаана, ямар нөөц хэрэгтэйг бич. Саад гарвал ямар өөр хувилбар сонгохоо урьдчилан төлөвлө.\\n\\nДасгал: “Хэрэв ______ тохиолдвол би ______ хийнэ” гэсэн 2 төлөвлөгөө бич.",
        "Дадал тогтоохын тулд шинэ үйлдлийг тогтмол хийдэг зүйлтэйгээ холбо. Эхний хувилбарыг маш жижиг байлгаж, хийсэн эсэхээ тэмдэглэ. Тасалдсан өдөр өөрийгөө буруутгахгүйгээр дараагийн боломж дээр үргэлжлүүл.\\n\\nДасгал: Өдөр бүрийн тогтсон дохио сонгоод түүнээс хойш 5 минутын үйлдэл хий.",
        "Талархал нь бэрхшээлийг үгүйсгэх биш, байгаа сайн зүйлээ анзаарах дадал юм. Бодит, тодорхой зүйлд таларх. Хүсэлдээ хүрэхийн тулд хийсэн өөрийн хүчин чармайлтыг ч үнэл.\\n\\nДасгал: Орой бүр өнөөдөр болсон 3 сайн зүйл, өөрийн хийсэн 1 зөв алхмыг бич.",
        "Саадыг урьдчилан таамаглаж, тус бүрт нь шийдэл бэлд. Саад нь цаг, мөнгө, мэдлэг, эрч хүч, орчин эсвэл айдас байж болно. Хянаж чадах зүйлдээ анхаар.\\n\\nДасгал: Болзошгүй 3 саад, тэдгээрт хэрэглэх 3 “хэрэв-тэгвэл” төлөвлөгөө гарга.",
        "Орчин нь үйлдлийг амар эсвэл хэцүү болгодог. Хэрэгтэй зүйлээ урьдчилан бэлдэж, саад болдог зүйлсийг багасга. Дэмждэг хүнтэй зорилгоо хуваалцаж болно.\\n\\nДасгал: Өнөөдөр зорилгодоо туслах нэг зүйлийг ойртуулж, нэг саадыг холдуул.",
        "Өдөрт хийх ажлаа бүгдийг зэрэг эхлүүлэхийн оронд хамгийн чухал нэг алхмыг сонго. Тодорхой хугацааны богино төвлөрөл, амралтыг ээлжлүүл.\\n\\nДасгал: Маргаашийн хамгийн чухал 1 ажлыг өнөө орой бичиж, хийх цагийг нь товло.",
        "Ахицын хэмжүүрээ урьдчилан сонго. Долоо хоног бүр хийсэн үйлдэл, гарсан үр дүн, сурсан зүйл, өөрчлөх зүйлээ шалга. Зөвхөн эцсийн үр дүнгээр өөрийгөө бүү дүгнэ.\\n\\nДасгал: Долоо хоногийн 10 минутын үнэлгээ хийж, дараагийн долоо хоногийн нэг сайжруулалтыг сонго.",
        "Төлөвлөгөө өөрчлөгдөх нь бүтэлгүйтэл биш. Шинэ мэдээлэл, нөхцөлд үндэслэн арга замаа засаж болно. Харин гол үнэт зүйл, зорилгын утгыг дахин нягтал.\\n\\nДасгал: Одоогийн арга ажиллахгүй байвал туршиж болох хоёр өөр хувилбар бич.",
        "Урамшуулал нь бодит ахицыг тэмдэглэхэд тусална. Өөрт тохирсон эрүүл, боломжийн урамшуулал сонго. Бусадтай харьцуулахын оронд өөрийн өмнөх ахицтай харьцуул.\\n\\nДасгал: Энэ долоо хоногийн жижиг амжилтаа нэрлээд өөртөө таатай амралт төлөвлө.",
        "Эхлэхийн тулд төгс нөхцөл хүлээх шаардлагагүй. Эхний алхмыг 5 минутын хэмжээнд жижигрүүл. Хийсний дараа дараагийн алхмаа сонго.\\n\\nДасгал: Энэ хичээлийг дуусмагц хийх 5 минутын бодит үйлдлээ бичээд одоо эхэл."
    )
    private val green = 0xFFE9E4FF.toInt()
    private val gold = 0xFFFFD36A.toInt()
    private val cream = 0xFF080A1B.toInt()
    private val muted = 0xFFB8B5D0.toInt()

    private fun panelBackground(radius: Float = 18f): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF171A35.toInt(), 0xFF090D24.toInt())
        ).apply {
            cornerRadius = radius
            setStroke(2, 0xFFFFD36A.toInt())
        }

    private fun styleGoldButton(button: Button) {
        button.setTextColor(0xFF080A1B.toInt())
        button.textSize = 13f
        button.typeface = Typeface.DEFAULT_BOLD
        button.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFFFFE7A0.toInt(), 0xFFFFB52E.toInt())
        ).apply { cornerRadius = 14f; setStroke(1, 0xFFFFF0B8.toInt()) }
        button.isAllCaps = false
        button.setPadding(10, 10, 10, 10)
    }

    private fun styleDarkButton(button: Button) {
        button.setTextColor(0xFFF4EFFF.toInt())
        button.textSize = 12f
        button.typeface = Typeface.DEFAULT_BOLD
        button.background = panelBackground(14f)
        button.isAllCaps = false
        button.setPadding(8, 8, 8, 8)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Remove the retired layout preference only; all wish and alarm data stays intact.
        if (prefs.contains("desktop_mode")) prefs.edit().remove("desktop_mode").apply()
        buildScreen()
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7301)
        }
    }

    private fun load(): MutableList<Wish> {
        val raw = prefs.getString("wishes_json", null)
        if (raw == null) {
            val old = prefs.getString("wishes", "") ?: ""
            val legacy = old.split("\\n").filter { it.isNotBlank() }.map { Wish(System.nanoTime(), it, "Бусад", "Тодорхойгүй", "", false) }.toMutableList()
            if (legacy.isNotEmpty()) return legacy
            val starter = listOf(
                Wish(2026120401L, "Ханьдаа 5,000,000 төгрөг шилжүүлчихсэн. Баярлалаа!", "Гэр бүл", "Ойрын хугацаанд", "Хайртай хүнтэйгээ санхүүгийн дэмжлэгээ хуваалцаж байгаадаа баяртай байна.", false, goal="Ханьдаа 5,000,000₮-ийн дэмжлэг үзүүлэх.", plan="Орлого, зайлшгүй зардлаа тооцоолж, шилжүүлгийн мөнгөө тусад нь бэлдэх.", nextAction="Шилжүүлэх боломжтой мөнгөө төсөвтөө тэмдэглэх.", gratitude=""),
                Wish(2026120402L, "Бөндөөлийн 500,000 төгрөгийг өгчихсөн. Баярлалаа!", "Санхүү", "Ойрын хугацаанд", "Амлалтаа биелүүлж, сэтгэл амар байгаадаа баяртай байна.", false, goal="Бөндөөлийн 500,000₮-ийн төлбөрийг барагдуулах.", plan="Төлбөрийн хугацаа, боломжит мөнгөө нягталж, төлөлтөө баталгаажуулах.", nextAction="Төлбөрийн мэдээллээ шалгах.", gratitude=""),
                Wish(2026120403L, "PayOn-ы хугацаа хэтэрсэн зээлээ бүрэн хаачихсан. Баярлалаа!", "Санхүү", "Ойрын хугацаанд", "Өр төлбөрөө цэгцэлж, санаа амар байгаадаа баяртай байна.", false, goal="PayOn дахь хугацаа хэтэрсэн зээлээ бүрэн төлж хаах.", plan="Үлдэгдэл, нэмэгдэл төлбөрийг албан ёсоор лавлаж, төлөлтийн баримтаа хадгалах.", nextAction="Зээлийн эцсийн үлдэгдлээ шалгах.", gratitude=""),
                Wish(2026120404L, "Машиныхаа төлбөрийг бүрэн төлж дуусгаад, эхнэр Эвшинхоролынхоо нэр дээр шилжүүлчихсэн. Баярлалаа!", "Гэр бүл", "Ойрын хугацаанд", "Бид хоёрын хамтын хөрөнгө болсон машиндаа баяртай байна.", false, goal="Машины төлбөрийг бүрэн дуусгаж, өмчлөх эрхийн шилжүүлгийг албан ёсоор баталгаажуулах.", plan="Үлдэгдэл төлбөр, гэрчилгээ болон шилжүүлгийн бичиг баримтыг шалгах.", nextAction="Төлбөрийн үлдэгдэл, шилжүүлгийн шаардлагыг лавлах.", gratitude=""),
                Wish(2026120405L, "Миний хоёр банкны дансны нийт үлдэгдэл 48,234,000₮ байна. Баярлалаа!", "Санхүү", "Урт хугацаанд", "Хуримтлалаа өсгөж, санхүүгийн нөөцтэй болж байгаадаа тайван байна.", false, goal="Банкны хуримтлалын зорилтот хэмжээндээ хүрч, нөөц мөнгөө тогтвортой хадгалах.", plan="Орлого, зарлагаа бүртгэж, хуримтлалын тусгай төсөв гаргах.", nextAction="Сарын хуримтлалын хэмжээгээ тогтоох.", gratitude=""),
                Wish(2026120406L, "Binance дансандаа 10,000 USDT-тэй болчихсон. Баярлалаа!", "Санхүү", "Урт хугацаанд", "Санхүүгийн зорилгоо төлөвлөгөөтэй хэрэгжүүлж байгаадаа итгэлтэй байна.", false, goal="Binance дансны хөрөнгийн зорилтот хэмжээг 10,000 USDT болгох.", plan="Эрсдэлээ хязгаарлаж, хөрөнгийн бүртгэл болон аюулгүй байдлаа тогтмол шалгах.", nextAction="Хөрөнгийн зорилго, эрсдэлийн хязгаараа бичих.", gratitude=""),
                Wish(2026120407L, "Pocket Option арилжаагаа үргэлжлүүлэх 2,000 ам.долларын төсөвтэй болчихсон. Баярлалаа!", "Санхүү", "Урт хугацаанд", "Суралцаж, сахилга баттай байх зорилгоо санаж байна.", false, goal="Арилжаанд ашиглах 2,000 ам.долларын тусдаа төсвийн зорилгод хүрэх.", plan="Зөвхөн алдаж болох хэмжээндээ багтааж, зээлсэн мөнгө ашиглахгүй, арилжааны тэмдэглэл хөтлөх.", nextAction="Эрсдэлийн дээд хязгаар болон зогсох дүрмээ бичих.", gratitude=""),
                Wish(2026120408L, "Ханьдаа iPhone 17 бэлэглэчихсэн. Баярлалаа!", "Гэр бүл", "Ойрын хугацаанд", "Хайртай хүнээ баярлуулж, инээмсэглэлийг нь харах сайхан байна.", false, goal="Ханьдаа iPhone 17 бэлэглэж баярлуулах.", plan="Төсөвтөө тохируулан худалдан авалт, баталгаа болон дагалдах хэрэгслийг шалгах.", nextAction="Бэлгийнхээ төлөвлөгөө, төсвийг баталгаажуулах.", gratitude="")
            )
            prefs.edit().putString("declaration", "Миний зорилго биелсэн. Баярлалаа, баярлалаа, баярлалаа. Би хүсэл мөрөөдлөө бодит төлөвлөгөө, өдөр тутмын үйлдлээр бүтээж байна.").apply()
            save(starter)
            return starter.toMutableList()
        }
        val arr = JSONArray(raw)
        val completedTitles = mapOf(
            2026120401L to "Ханьдаа 5,000,000 төгрөг шилжүүлчихсэн. Баярлалаа!",
            2026120402L to "Бөндөөлийн 500,000 төгрөгийг өгчихсөн. Баярлалаа!",
            2026120403L to "PayOn-ы хугацаа хэтэрсэн зээлээ бүрэн хаачихсан. Баярлалаа!",
            2026120404L to "Машиныхаа төлбөрийг бүрэн төлж дуусгаад, эхнэр Эвшинхоролынхоо нэр дээр шилжүүлчихсэн. Баярлалаа!",
            2026120405L to "Миний хоёр банкны дансны нийт үлдэгдэл 48,234,000₮ байна. Баярлалаа!",
            2026120406L to "Binance дансандаа 10,000 USDT-тэй болчихсон. Баярлалаа!",
            2026120407L to "Pocket Option арилжаагаа үргэлжлүүлэх 2,000 ам.долларын төсөвтэй болчихсон. Баярлалаа!",
            2026120408L to "Ханьдаа iPhone 17 бэлэглэчихсэн. Баярлалаа!"
        )
        var migrated = false
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val completedTitle = completedTitles[item.optLong("id")]
            if (completedTitle != null && item.optString("title") in listOf("Ханьдаа 5,000,000 төгрөг шилжүүлсэндээ баярлалаа","Бөндөөлийн 500,000 төгрөгийг өгсөндөө баярлалаа","PayOn-ы хугацаа хэтэрсэн зээлээ бүрэн хаасандаа баярлалаа","Машиныхаа төлбөрийг бүрэн төлж, эхнэрийнхээ нэр дээр шилжүүлсэндээ баярлалаа","Хоёр банкны дансандаа нийт 48,234,000 төгрөгийн хуримтлалтай болсондоо баярлалаа","Binance дансандаа 10,000 USDT-ийн зорилтот үлдэгдэлтэй болсондоо баярлалаа","Pocket Option-д зориулсан 2,000 ам.долларын тусдаа арилжааны төсөвтэй болсондоо баярлалаа","Ханьдаа iPhone 17 бэлэглэсэндээ баярлалаа")) {
                item.put("title", completedTitle)
                item.put("gratitude", "")
                migrated = true
            }
        }
        if (migrated) save((0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Wish(o.optLong("id"), o.optString("title"), o.optString("category", "Бусад"), o.optString("timeline", "Тодорхойгүй"), o.optString("feeling"), o.optBoolean("done"), (0 until o.optJSONArray("imageUris")?.length().orZero()).mapNotNull { j -> o.optJSONArray("imageUris")?.optString(j) }, o.optString("goal"), o.optString("plan"), o.optString("nextAction"), o.optString("gratitude"), (0 until o.optJSONArray("actionSteps")?.length().orZero()).mapNotNull { j -> o.optJSONArray("actionSteps")?.optString(j) }, (0 until o.optJSONArray("completedSteps")?.length().orZero()).mapNotNull { j -> o.optJSONArray("completedSteps")?.optInt(j) })
        })
        val out = mutableListOf<Wish>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Wish(o.optLong("id"), o.optString("title"), o.optString("category", "Бусад"), o.optString("timeline", "Тодорхойгүй"), o.optString("feeling"), o.optBoolean("done"), (0 until o.optJSONArray("imageUris")?.length().orZero()).mapNotNull { j -> o.optJSONArray("imageUris")?.optString(j) }, o.optString("goal"), o.optString("plan"), o.optString("nextAction"), o.optString("gratitude"), (0 until o.optJSONArray("actionSteps")?.length().orZero()).mapNotNull { j -> o.optJSONArray("actionSteps")?.optString(j) }, (0 until o.optJSONArray("completedSteps")?.length().orZero()).mapNotNull { j -> o.optJSONArray("completedSteps")?.optInt(j) }))
        }
        return out
    }

    private fun save(items: List<Wish>) {
        val arr = JSONArray()
        items.forEach { w ->
            arr.put(JSONObject().put("id", w.id).put("title", w.title).put("category", w.category).put("timeline", w.timeline).put("feeling", w.feeling).put("done", w.done).put("imageUris", JSONArray(w.imageUris)).put("goal", w.goal).put("plan", w.plan).put("nextAction", w.nextAction).put("gratitude", w.gratitude).put("actionSteps", JSONArray(w.actionSteps)).put("completedSteps", JSONArray(w.completedSteps)))
        }
        prefs.edit().putString("wishes_json", arr.toString()).apply()
    }


    private fun suggestedActionSteps(w: Wish): List<String> {
        if (w.actionSteps.isNotEmpty()) return w.actionSteps
        return when (w.id) {
            2026120401L -> listOf("Ханьтайгаа 5 сая төгрөгийн дэмжлэгийн зорилго, хугацаагаа ярилцах.", "Сарын орлого, зайлшгүй зардлаа бичиж, үлдэх мөнгөө тооцох.", "Шилжүүлэх мөнгийг өдөр тутмын зардлаас тусад нь хуримтлуулах.", "Шилжүүлгийн өмнө дансны мэдээллийг ханьтайгаа нягтлах.", "5,000,000₮-ийг шилжүүлж, баримтаа хадгалах.")
            2026120402L -> listOf("Бөндөөлийн төлбөрийн мэдээлэл, хугацааг дахин нягтлах.", "500,000₮-ийг төсөвтөө тусгаж, шаардлагатай зардлаа тооцох.", "Төлбөр хийх мөнгөө бэлдэх.", "Мөнгө шилжүүлэх эсвэл биечлэн өгөх аргаа тохирох.", "500,000₮-ийг өгч, хүлээн авсныг баталгаажуулах.")
            2026120403L -> listOf("PayOn апп эсвэл албан ёсны сувгаар зээлийн үлдэгдлээ шалгах.", "Хүү, нэмэгдэл төлбөр, хаалтын дүнг лавлах.", "Төлөх боломжтой мөнгөө төсөвтэйгөө тулгах.", "Зээлээ төлж, хаалтын баримт авах.", "Зээл бүрэн хаагдсан эсэхийг апп/албан ёсны сувгаар дахин баталгаажуулах.")
            2026120404L -> listOf("Машины зээлийн болон төлбөрийн яг үлдэгдлийг лавлах.", "Үлдэгдэл төлбөрөө төлөх хугацаа, эх үүсвэрээ төлөвлөх.", "Төлбөрөө хийж, төлсөн баримтаа авах.", "Өмчлөл шилжүүлэхэд шаардлагатай бичиг баримтыг холбогдох байгууллагаас лавлах.", "Эвшинхоролын нэр дээр шилжүүлгийг дуусгаж, гэрчилгээ/бүртгэлээ шалгах.")
            2026120405L -> listOf("Хоёр дансны одоогийн үлдэгдлээ банкны апп дээрээс шалгах.", "Нийт 48,234,000₮ зорилгоо сарын хуримтлалын хэмжээнд хуваах.", "Орлого, тогтмол зардлаа долоо хоног бүр тэмдэглэх.", "Хуримтлалын мөнгийг тусдаа байлгаж, автомат шилжүүлэг тохируулах боломжийг шалгах.", "Сар бүр үлдэгдлээ шалгаж, зорилтот дүнд хүрснээ баталгаажуулах.")
            2026120406L -> listOf("Binance дансны хамгаалалт, хоёр шатлалт баталгаажуулалтаа шалгах.", "10,000 USDT зорилгоо хугацаа болон бодит хуримтлалын төлөвлөгөөнд хуваах.", "Алдаж болох хэмжээнээс хэтрэхгүй хөрөнгийн хязгаараа тогтоох.", "Хөрөнгө, орлого, зарлагаа тогтмол бүртгэх; баталгаагүй өгөөж амлалтаас зайлсхийх.", "Үлдэгдлээ аюулгүй шалгаж, 10,000 USDT зорилгод хүрснээ баталгаажуулах.")
            2026120407L -> listOf("Pocket Option-ийн эрсдэл, нөхцөл, мөнгө татах дүрмийг дахин судлах.", "Өр, зээл, гэр бүлийн хэрэгцээний мөнгөнөөс тусад нь төсөв гаргах.", "2,000 ам.долларыг шууд хийхгүйгээр хуримтлуулах бодит хуваарь гаргах.", "Демо дээр стратегиа туршиж, арилжааны тэмдэглэл хөтлөх.", "Зөвхөн алдаж болох мөнгөөр, урьдчилан тогтоосон алдагдлын хязгаартай шийдвэр гаргах.")
            2026120408L -> listOf("iPhone 17-ийн яг загвар, багтаамж, өнгийг ханьтайгаа ярилцах эсвэл сонголтыг нь мэдэх.", "Албан ёсны баталгаа, найдвартай худалдагч, үнийг харьцуулах.", "Өрхийн хэрэгцээ, хуримтлалд нөлөөлөхгүй бэлгийн төсөв гаргах.", "Худалдан авалтаа хийж, баримт болон баталгааг хадгалах.", "Бэлгээ ханьдаа өгч, хамтдаа баярлах.")
            else -> listOf("Хүслээ хэмжигдэхүйц жижиг зорилго болгон тодорхойлох.", "Өнөөгийн нөхцөл, боломжит нөөцөө жагсаах.", "Өнөөдөр 10–15 минутад хийж болох хамгийн жижиг алхмаа сонгох.", "Алхмаа хийж, үр дүнгээ тэмдэглэх.", "Дараагийн алхмаа сонгож, зорилго биелтэл давтах.")
        }
    }

    private fun editActionSteps(w: Wish) {
        val current = suggestedActionSteps(w)
        val editor = EditText(this).apply {
            hint = "Нэг мөрөнд нэг алхам бичээрэй"
            minLines = 7
            setText(current.joinToString("\n"))
        }
        AlertDialog.Builder(this)
            .setTitle("Үйлдлийн алхмуудаа өөрчлөх")
            .setMessage("Хийж болох жижиг, тодорхой үйлдлүүдийг дарааллаар нь бичээрэй.")
            .setView(editor)
            .setNegativeButton("Болих", null)
            .setPositiveButton("Хадгалах") { _, _ ->
                val updatedSteps = editor.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
                if (updatedSteps.isEmpty()) {
                    Toast.makeText(this, "Ядаж нэг алхам оруулна уу.", Toast.LENGTH_SHORT).show()
                } else {
                    val updated = load().map { item ->
                        if (item.id == w.id) {
                            val oldSteps = suggestedActionSteps(item)
                            val checkedTexts = oldSteps.indices.filter { it in item.completedSteps }.map { oldSteps[it] }
                            val newCompleted = updatedSteps.indices.filter { updatedSteps[it] in checkedTexts }
                            item.copy(actionSteps = updatedSteps, completedSteps = newCompleted)
                        } else item
                    }
                    save(updated)
                    renderList()
                }
            }.show()
    }

    private fun toggleActionStep(wishId: Long, stepIndex: Int, checked: Boolean) {
        val updated = load().map { item ->
            if (item.id != wishId) item else {
                val steps = suggestedActionSteps(item)
                val completed = item.completedSteps.filter { it in steps.indices }.toMutableSet()
                if (stepIndex in steps.indices) {
                    if (checked) completed.add(stepIndex) else completed.remove(stepIndex)
                }
                item.copy(actionSteps = steps, completedSteps = completed.sorted())
            }
        }
        save(updated)
        renderList()
    }
    private fun buildScreen() {
        window.statusBarColor = 0xFF080A1B.toInt()
        window.navigationBarColor = 0xFF080A1B.toInt()
        fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cream)
            setPadding(dp(10), dp(10), dp(10), dp(6))
        }
        fun addChrome(view: View, params: LinearLayout.LayoutParams) {
            root.addView(view, params)
        }

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(8))
        }
        val brandText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        brandText.addView(TextView(this).apply {
            text = "✺  ХҮСЛИЙН САМБАР"
            textSize = 25f
            setTextColor(gold)
            typeface = Typeface.create("serif", Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        brandText.addView(TextView(this).apply {
            text = "Мөрөөдлөө төлөвлө  •  Үйлдлээрээ бүтээ  •  Баярлалаа"
            textSize = 12f
            setTextColor(muted)
            gravity = Gravity.CENTER
        })
        brand.addView(brandText, LinearLayout.LayoutParams(-1, -2))
        addChrome(brand, LinearLayout.LayoutParams(-1, -2))

        val tabScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
        }
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val menuLabels = listOf("⌂  Нүүр", "♡  Хүслүүд", "☑  Төлөвлөгөө", "▥  Ахиц", "▤  Хичээл", "✧  AI зөвлөх")
        navigationButtons.clear()
        menuLabels.forEachIndexed { i, label ->
            val targetTab = when (i) { 0 -> 0; 1 -> 6; 2 -> 1; 3 -> 3; 4 -> 2; else -> 5 }
            val b = Button(this).apply {
                text = label
                styleDarkButton(this)
                setOnClickListener { tab = targetTab; render() }
            }
            navigationButtons.add(targetTab to b)
            tabs.addView(b, LinearLayout.LayoutParams(-2, dp(54)).apply { setMargins(dp(2), dp(1), dp(2), dp(4)) })
        }
        tabScroll.addView(tabs, android.view.ViewGroup.LayoutParams(-1, -2))
        addChrome(tabScroll, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(6)) })

        search = EditText(this).apply {
            hint = "Хүслээ хайх…"
            setSingleLine(true)
            setTextColor(green)
            setHintTextColor(muted)
            setPadding(14, 8, 14, 8)
            background = panelBackground(14f)
            addTextChangedListener(SimpleWatcher { renderList() })
        }
        addChrome(search, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(2), 0, dp(8)) })

        primaryActionsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val primaryActions = primaryActionsRow
        val add = Button(this).apply {
            text = "+  Хүсэл нэмэх"
            styleGoldButton(this)
            setOnClickListener { editWish(null) }
        }
        primaryActions.addView(add, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(2, 2, 4, 6) })
        val alarm = Button(this).apply {
            text = "◷  Сэрүүлэг"
            styleDarkButton(this)
            setOnClickListener { chooseAlarm() }
        }
        primaryActions.addView(alarm, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 2, 2, 6) })
        addChrome(primaryActions, LinearLayout.LayoutParams(-1, -2))

        backupRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val backup = backupRow
        backup.addView(Button(this).apply {
            text = "Нөөцлөх"
            styleDarkButton(this)
            setOnClickListener { exportBackup() }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(2, 0, 4, 6) })
        backup.addView(Button(this).apply {
            text = "Сэргээх"
            styleDarkButton(this)
            setOnClickListener { importBackup() }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(4, 0, 2, 6) })
        addChrome(backup, LinearLayout.LayoutParams(-1, -2))

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { clipToPadding = false; setPadding(0, 2, 0, 12) }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        render()
    }

    private fun render() {
        navigationButtons.forEach { (target, button) ->
            if (target == tab) styleGoldButton(button) else styleDarkButton(button)
            button.isSelected = target == tab
            button.textSize = if (target == tab) 13f else 12f
        }
        search.visibility = if (tab == 1 || tab == 6) View.VISIBLE else View.GONE
        primaryActionsRow.visibility = if (tab == 0) View.GONE else View.VISIBLE
        backupRow.visibility = if (tab == 0) View.GONE else View.VISIBLE
        renderList()
    }



    private fun renderAiImageStudio() {
        list.addView(TextView(this).apply { text = "✧  AI ЗУРАГ БҮТЭЭХ"; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(8, 20, 8, 12) })
        list.addView(TextView(this).apply {
            text = "ChatGPT апп руу хүсэлт болон зургаа дамжуулна. ChatGPT-д зургаа үүсгүүлж/засуулсны дараа Gallery-д хадгалаад эндээс хүсэлдээ нэмнэ."
            textSize = 14f; setTextColor(muted); setPadding(8, 4, 8, 12)
        })
        val wishItems = load()
        val wishPicker = Spinner(this)
        wishPicker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, wishItems.map { it.title })
        list.addView(TextView(this).apply { text = "Үр дүнг аль хүсэлд нэмэх вэ?"; setTextColor(green); setPadding(8, 8, 8, 4) })
        list.addView(wishPicker)

        val prompt = EditText(this).apply {
            hint = "Жишээ: Эх зураг дахь хүмүүсийн царай, төрхийг хэвээр хадгалж, далайн эргийн нар жаргах үеийн бодит мэт зураг болго..."
            minLines = 4; gravity = Gravity.TOP; setTextColor(green); setHintTextColor(muted); setPadding(12, 12, 12, 12); background = panelBackground(12f)
        }
        list.addView(TextView(this).apply { text = "Зургийн тайлбар / ChatGPT-д өгөх заавар"; setTextColor(green); setPadding(8, 12, 8, 4) })
        list.addView(prompt, LinearLayout.LayoutParams(-1, -2))

        val baseImageStatus = TextView(this).apply {
            text = prefs.getString("face_edit_base_uri", null)?.let { "Сонгосон эх зураг: бэлэн" } ?: "Эх зураг сонгоогүй байна."
            textSize = 13f; setTextColor(muted); setPadding(8, 8, 8, 4)
        }
        list.addView(TextView(this).apply { text = "ЗУРАГ ЗАСВАРЛАХ ЭХ ЗУРАГ"; setTextColor(gold); setPadding(8, 16, 8, 4) })
        list.addView(Button(this).apply {
            text = "Галерейгаас эх зураг сонгох"
            styleDarkButton(this)
            setOnClickListener {
                val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                }
                startActivityForResult(picker, faceEditBaseImageRequest)
            }
        })
        list.addView(baseImageStatus)

        val status = TextView(this).apply {
            text = "Эхлээд тайлбараа бичнэ. Зураг засах бол эх зураг сонгоно."
            textSize = 13f; setTextColor(muted); setPadding(8, 10, 8, 10)
        }
        fun shareWithChatGpt(includeImage: Boolean) {
            val description = prompt.text.toString().trim()
            val wish = wishItems.getOrNull(wishPicker.selectedItemPosition)
            if (description.isBlank() || wish == null) {
                status.text = "Зургийн тайлбар болон хүсэл сонгоно уу."
                return
            }
            val imageUri = prefs.getString("face_edit_base_uri", null)?.let { android.net.Uri.parse(it) }
            if (includeImage && imageUri == null) {
                status.text = "Эхлээд Gallery-гаас засах зургаа сонгоно уу."
                return
            }
            val instruction = "Би Хүслийн самбар апп-аас хүсэлт илгээж байна. Зорилтот хүсэл: ${wish.title}.\n\nЗААВАР: ${description}\n\nХэрэв зураг хавсаргасан бол түүнийг эх зураг болгон ашигла. Зааварт заагаагүй хүмүүсийн царай, төрх болон зургийн чухал хэсгийг өөрчлөхгүй. Үр дүнг зураг хэлбэрээр гарга."
            try {
                val shareIntent = if (includeImage && imageUri != null) {
                    Intent(Intent.ACTION_SEND).apply {
                        type = contentResolver.getType(imageUri) ?: "image/*"
                        putExtra(Intent.EXTRA_TEXT, instruction)
                        putExtra(Intent.EXTRA_STREAM, imageUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        clipData = android.content.ClipData.newUri(contentResolver, "Хүслийн самбар эх зураг", imageUri)
                    }
                } else {
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, instruction)
                    }
                }
                startActivity(Intent.createChooser(shareIntent, "ChatGPT-д илгээх"))
                status.text = "ChatGPT нээгдэхэд хүсэлтээ илгээнэ үү. Зураг үүссэний дараа Gallery-д хадгална."
            } catch (_: android.content.ActivityNotFoundException) {
                status.text = "Хуваалцах апп олдсонгүй. ChatGPT апп суусан эсэхийг шалгана уу."
            } catch (error: Exception) {
                status.text = "Илгээхэд алдаа гарлаа: " + (error.message ?: "дахин оролдоно уу.")
            }
        }

        list.addView(Button(this).apply {
            text = "✧  Сонгосон эх зургийг ChatGPT-ээр засах"
            styleGoldButton(this)
            setOnClickListener { shareWithChatGpt(true) }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) })
        list.addView(Button(this).apply {
            text = "✧  ChatGPT-ээр шинэ зураг үүсгэх"
            styleGoldButton(this)
            setOnClickListener { shareWithChatGpt(false) }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 4, 0, 8) })
        list.addView(status)
        list.addView(TextView(this).apply {
            text = """АШИГЛАХ ЗААВАР
1. Хүсэлтээ бичнэ. Засварлах бол эх зургаа сонгоно.
2. Тохирох товчийг дарж ChatGPT-г сонгоод хүсэлтээ илгээнэ.
3. ChatGPT-ийн гаргасан зургийг утасны Gallery-д хадгална.
4. Хүслийн самбартаа буцаж, тухайн хүслээ засах хэсгээс Gallery-ийн зургаа нэмнэ.

АНХААР: Энэ нь ChatGPT апп руу гараар дамжуулах арга. Хүслийн самбар ChatGPT-ийн зургийг автоматаар буцаан татаж авч чадахгүй. ChatGPT Go захиалга нь OpenAI API эрх биш. Нүүрний зураг ашиглахдаа тухайн хүний зөвшөөрлийг авна."""
            textSize = 12f; setTextColor(muted); setPadding(10, 12, 10, 18); background = panelBackground(14f)
        })
    }

    private fun generateWishImage(server: String, accessToken: String, prompt: String, wishId: Long, status: TextView, button: Button) {
        Thread {
            var message = "Зураг үүсгэж чадсангүй."
            var saved = false
            try {
                val connection = URL(server + "/v1/images/generate").openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 240000
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "Bearer " + accessToken)
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Accept", "application/json")
                try {
                    val body = JSONObject().put("prompt", prompt).toString().toByteArray(Charsets.UTF_8)
                    connection.outputStream.use { it.write(body) }
                    val code = connection.responseCode
                    val responseText = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    val response = try { JSONObject(responseText) } catch (_: Exception) { JSONObject() }
                    if (code !in 200..299) throw IllegalStateException(response.optString("error").ifBlank { "Серверийн алдаа (" + code + ")." })
                    val encoded = response.optString("image_base64")
                    if (encoded.isBlank()) throw IllegalStateException("Сервер зураг буцаасангүй.")
                    val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "HusliinSambar_AI_" + System.currentTimeMillis() + ".png")
                        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HusliinSambar")
                            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IllegalStateException("Зургийг утсанд хадгалж чадсангүй.")
                    try {
                        contentResolver.openOutputStream(uri).use { output ->
                            requireNotNull(output) { "Зураг бичих боломжгүй." }
                            output.write(bytes)
                        }
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            val done = android.content.ContentValues().apply { put(android.provider.MediaStore.Images.Media.IS_PENDING, 0) }
                            contentResolver.update(uri, done, null, null)
                        }
                    } catch (error: Exception) {
                        contentResolver.delete(uri, null, null)
                        throw error
                    }
                    save(load().map { item -> if (item.id == wishId) item.copy(imageUris = (item.imageUris + uri.toString()).distinct().takeLast(5)) else item })
                    saved = true
                    message = "✓ AI зураг үүслээ. Хүслийн самбар болон Gallery → Pictures/HusliinSambar хавтсанд хадгаллаа."
                } finally { connection.disconnect() }
            } catch (error: Exception) {
                message = "Алдаа: " + (error.message ?: "Сервертэй холбогдож чадсангүй.")
            }
            runOnUiThread {
                status.text = message
                button.isEnabled = true
                if (saved) renderList()
            }
        }.start()
    }

    private fun readImageBytesLimited(input: java.io.InputStream, maxBytes: Int = 8 * 1024 * 1024): ByteArray {
        input.use { stream ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= maxBytes) { "Зургийн хэмжээ 8 MB-аас хэтэрсэн байна." }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }

    private fun generateFaceEditedImage(server: String, accessToken: String, description: String, wishId: Long, baseUri: android.net.Uri, selectedPeople: List<Int>, status: TextView, button: Button) {
        Thread {
            var message = "Зураг засаж чадсангүй."
            var saved = false
            try {
                val boundary = "----HusliinSambar" + System.currentTimeMillis()
                val connection = URL(server + "/v1/images/edit").openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 30000
                connection.readTimeout = 300000
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "Bearer " + accessToken)
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                connection.setRequestProperty("Accept", "application/json")
                try {
                    val refs = mutableListOf<Triple<String, String, ByteArray>>()
                    val baseBytes = contentResolver.openInputStream(baseUri)?.let { readImageBytesLimited(it) } ?: throw IllegalStateException("Эх зургийг уншиж чадсангүй.")
                    val baseMime = contentResolver.getType(baseUri)?.takeIf { it in listOf("image/png", "image/jpeg", "image/webp") } ?: "image/jpeg"
                    refs.add(Triple("base-image.jpg", baseMime, baseBytes))
                    val profile1 = try { JSONArray(prefs.getString("face_profile_photos", "[]")) } catch (_: Exception) { JSONArray() }
                    for (person in selectedPeople) {
                        when(person) {
                            1 -> for (i in 0 until profile1.length()) {
                                val path = profile1.optString(i)
                                if (path.isNotBlank()) {
                                    val bytes = java.io.File(path).takeIf { it.exists() }?.inputStream()?.let { readImageBytesLimited(it) } ?: continue
                                    refs.add(Triple("person1-angle-${i+1}.jpg", "image/jpeg", bytes))
                                }
                            }
                            2, 3 -> {
                                val key = if (person == 2) "face_profile_person2_uri" else "face_profile_person3_uri"
                                getGalleryFaceProfileUris(key).forEachIndexed { index, value ->
                                    val uri = android.net.Uri.parse(value)
                                    val bytes = contentResolver.openInputStream(uri)?.let { readImageBytesLimited(it) } ?: return@forEachIndexed
                                    val mime = contentResolver.getType(uri)?.takeIf { it in listOf("image/png", "image/jpeg", "image/webp") } ?: "image/jpeg"
                                    refs.add(Triple("person${person}-angle-${index+1}.jpg", mime, bytes))
                                }
                            }
                        }
                    }
                    if (refs.size <= 1) throw IllegalStateException("Сонгосон нүүрний лавлах зургийг уншиж чадсангүй.")
                    if (refs.any { it.third.size > 8 * 1024 * 1024 } || refs.sumOf { it.third.size.toLong() } > 60L * 1024 * 1024) {
                        throw IllegalStateException("Зургийн хэмжээ хэтэрсэн байна. Нэг зураг 8 MB, нийт 60 MB-аас бага байх ёстой.")
                    }
                    val mapping = selectedPeople.joinToString("; ") { id -> "Зураг дахь ${id}-р хүний нүүрэнд зөвхөн ${id}-р хүний лавлах зургийг ашигла." }
                    val finalPrompt = "Эхний файл бол засах үндсэн зураг. Дараагийн файлууд нэрэндээ заасан хүний нүүрний лавлах өнцгүүд. Зөвхөн сонгосон хүний нүүрний төрхийг лавлахтай аль болох төстэй, байгалийн байдлаар зас. Бусад хүмүүсийн нүүр, бие, хувцас, байрлал, орчин, гэрэлтүүлгийг өөрчлөхгүй. Нүүр давхардуулахгүй. Хүний тоог өөрчлөхгүй. Хүссэн дүр зураг: $description. Хүний зурагт тааруулах: $mapping"
                    val out = connection.outputStream
                    fun writeText(value: String) { out.write(value.toByteArray(Charsets.UTF_8)) }
                    writeText("--$boundary\r\nContent-Disposition: form-data; name=\"prompt\"\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n$finalPrompt\r\n")
                    refs.forEach { (name, mime, bytes) ->
                        writeText("--$boundary\r\nContent-Disposition: form-data; name=\"images\"; filename=\"$name\"\r\nContent-Type: $mime\r\n\r\n")
                        out.write(bytes); writeText("\r\n")
                    }
                    writeText("--$boundary--\r\n")
                    out.flush(); out.close()
                    val code = connection.responseCode
                    val responseText = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    val response = try { JSONObject(responseText) } catch (_: Exception) { JSONObject() }
                    if (code !in 200..299) throw IllegalStateException(response.optString("error").ifBlank { "Серверийн алдаа ($code)." })
                    val encoded = response.optString("image_base64")
                    if (encoded.isBlank()) throw IllegalStateException("AI зассан зураг буцаасангүй.")
                    val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "HusliinSambar_Edit_" + System.currentTimeMillis() + ".png")
                        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HusliinSambar")
                            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IllegalStateException("Зургийг хадгалж чадсангүй.")
                    try {
                        contentResolver.openOutputStream(uri).use { output ->
                            requireNotNull(output) { "Зураг бичих боломжгүй." }; output.write(bytes)
                        }
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            val done = android.content.ContentValues().apply { put(android.provider.MediaStore.Images.Media.IS_PENDING, 0) }
                            contentResolver.update(uri, done, null, null)
                        }
                    } catch (error: Exception) { contentResolver.delete(uri, null, null); throw error }
                    save(load().map { item -> if (item.id == wishId) item.copy(imageUris = (item.imageUris + uri.toString()).distinct().takeLast(5)) else item })
                    saved = true
                    message = "✓ AI засвар дууслаа. Шинэ зураг хүслийн самбар болон Gallery-д хадгалагдлаа."
                } finally { connection.disconnect() }
            } catch (error: Exception) { message = "Алдаа: " + (error.message ?: "Сервертэй холбогдож чадсангүй.") }
            runOnUiThread { status.text = message; button.isEnabled = true; if (saved) renderList() }
        }.start()
    }

    private fun renderProfile() {
        val saved = try { JSONArray(prefs.getString("face_profile_photos", "[]")) } catch (_: Exception) { JSONArray() }
        list.addView(TextView(this).apply {
            text = "👤  МИНИЙ PROFILE"
            textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(8,20,8,12)
        })
        list.addView(TextView(this).apply {
            text = "Нүүрний лавлахыг бүртгэхдээ зөвхөн өөрийнхөө зургийг ашиглана. Өөр хүний зураг нэмэх бол тухайн хүний зөвшөөрлийг заавал авна уу."
            textSize = 14f; setTextColor(muted); setPadding(8,4,8,14)
        })
        list.addView(TextView(this).apply {
            text = "1-р хүн • Миний нүүр"
            textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(green); setPadding(8,8,8,4)
        })
        list.addView(TextView(this).apply {
            text = "Камераар бүртгэсэн өнцөг: ${saved.length()}/5"
            textSize = 14f; setTextColor(muted); setPadding(8,4,8,8)
        })
        list.addView(Button(this).apply {
            text = if (saved.length() == 5) "Миний нүүрний лавлахыг шинэчлэх" else "Камераар нүүрээ бүртгүүлэх"
            setOnClickListener { startActivity(Intent(this@MainActivity, FaceProfileActivity::class.java)) }
        })
        list.addView(TextView(this).apply {
            text = "2-р хүн • Нэмэлт нүүрний лавлах"
            textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(green); setPadding(8,18,8,4)
        })
        addGalleryFaceProfileButton(2, "face_profile_person2_uri")
        list.addView(TextView(this).apply {
            text = "3-р хүн • Нэмэлт нүүрний лавлах"
            textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(green); setPadding(8,18,8,4)
        })
        addGalleryFaceProfileButton(3, "face_profile_person3_uri")
        list.addView(TextView(this).apply {
            text = "НУУЦЛАЛ\nНүүрний лавлах зураг зөвхөн энэ төхөөрөмжийн аппын хувийн тохиргоонд хадгалагдана. Нэмэх хүний зөвшөөрлийг авна уу. Энэ бүртгэл нь утасны Face Unlock биш. Одоогоор эдгээр нь ирээдүйн AI зураг үүсгэх/засах холболтын лавлах материал бөгөөд нүүр солих AI үйлчилгээ хараахан холбогдоогүй."
            textSize = 13f; setTextColor(muted); setPadding(8,18,8,8)
        })
    }

    private fun getGalleryFaceProfileUris(preferenceKey: String): List<String> {
        val raw = prefs.getString(preferenceKey, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.distinct().take(5)
        } catch (_: Exception) {
            listOf(raw).filter { it.isNotBlank() }
        }
    }

    private fun decodeFaceProfileThumbnail(uri: android.net.Uri, targetSize: Int = 228): android.graphics.Bitmap? {
        return try {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetSize && bounds.outHeight / (sample * 2) >= targetSize) sample *= 2
            val options = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
        } catch (_: Exception) { null }
    }

    private fun addGalleryFaceProfileButton(person: Int, preferenceKey: String) {
        val savedUris = getGalleryFaceProfileUris(preferenceKey)
        list.addView(TextView(this).apply {
            text = if (savedUris.isEmpty()) "Одоогоор зураг нэмээгүй." else "✓ Нүүрний лавлах зураг: ${savedUris.size}/5"
            textSize = 14f; setTextColor(if (savedUris.isEmpty()) muted else green); setPadding(8,4,8,6)
        })
        if (savedUris.isNotEmpty()) {
            val previews = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            savedUris.forEachIndexed { index, value ->
                try {
                    val bitmap = decodeFaceProfileThumbnail(android.net.Uri.parse(value))
                    if (bitmap != null) {
                        previews.addView(ImageView(this).apply {
                            setImageBitmap(bitmap)
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            contentDescription = "$person-р хүний нүүрний лавлах зураг ${index + 1}"
                            background = panelBackground(12f)
                            setPadding(3, 3, 3, 3)
                        }, LinearLayout.LayoutParams(76, 76).apply { setMargins(4, 2, 4, 8) })
                    }
                } catch (_: Exception) { }
            }
            list.addView(previews)
        }
        list.addView(Button(this).apply {
            text = if (savedUris.isEmpty()) "Галерейгаас $person-р хүний зураг сонгох" else "$person-р хүний өнцгийн зураг нэмэх/солих"
            isEnabled = savedUris.size < 5
            setOnClickListener {
                val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                startActivityForResult(picker, if (person == 2) faceProfilePerson2Request else faceProfilePerson3Request)
            }
        })
        if (savedUris.isNotEmpty()) {
            list.addView(Button(this).apply {
                text = "$person-р хүний бүх зургийг устгах"
                styleDarkButton(this)
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity).setTitle("Нүүрний лавлах устгах")
                        .setMessage("Энэ хүний хадгалсан бүх лавлах зургийг устгах уу?")
                        .setNegativeButton("Болих", null).setPositiveButton("Устгах") { _, _ ->
                            savedUris.forEach { value ->
                                try { contentResolver.releasePersistableUriPermission(android.net.Uri.parse(value), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                            }
                            prefs.edit().remove(preferenceKey).apply()
                            renderProfile()
                        }.show()
                }
            })
        }
    }

    private fun renderMobileHome() {
        val wishes = load()
        if (wishes.isEmpty()) {
            val welcome = LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(22,30,22,30)
                background=panelBackground(24f)
            }
            welcome.addView(TextView(this).apply {
                text="✿  ТАВТАЙ МОРИЛНО УУ!"; textSize=22f
                typeface=Typeface.create("serif",Typeface.BOLD); setTextColor(gold); gravity=Gravity.CENTER
            })
            welcome.addView(TextView(this).apply {
                text="Мөрөөдлөө зураг, зорилго, үйлдэлтэйгээ хамт бүтээж эхлээрэй."
                textSize=15f; setTextColor(0xFFE4DDF5.toInt()); gravity=Gravity.CENTER; setPadding(0,12,0,14)
            })
            welcome.addView(Button(this).apply { text="＋  Эхний хүслээ нэмэх"; styleGoldButton(this); setOnClickListener { editWish(null) } })
            list.addView(welcome,LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,12,0,14) })
            return
        }
        val selectedId=prefs.getLong("featured_wish_id",wishes.first().id)
        val w=wishes.firstOrNull { it.id==selectedId } ?: wishes.first()
        val steps=suggestedActionSteps(w)
        val done=w.completedSteps.filter { it in steps.indices }.toSet()
        val pct=WishProgress.percent(steps.size,w.completedSteps)
        fun section(title:String,icon:String,color:Int): LinearLayout {
            val box=LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; setPadding(12,12,12,12)
                background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF171A35.toInt(),0xFF090D24.toInt())
                ).apply { cornerRadius=20f; setStroke(2,color) }
            }
            box.addView(TextView(this).apply {
                text="$icon  $title"; textSize=16f; typeface=Typeface.DEFAULT_BOLD
                setTextColor(color); setPadding(2,0,2,8)
            })
            return box
        }
        val featured=section(if(w.done) "ХҮСЭЛ БИЕЛСЭН!" else "МИНИЙ ОНЦЛОХ ХҮСЭЛ","✦",0xFFFFD36A.toInt())
        val top=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val imageWidth=(resources.displayMetrics.widthPixels*0.39f).toInt()
        val photo=ImageView(this).apply {
            scaleType=ImageView.ScaleType.CENTER_CROP
            background=GradientDrawable().apply { cornerRadius=16f; setStroke(2,0xFFFFD36A.toInt()); setColor(0xFF22213E.toInt()) }
            if(w.imageUris.isNotEmpty()) setImageURI(android.net.Uri.parse(w.imageUris.first()))
            else setImageResource(android.R.drawable.ic_menu_gallery)
            contentDescription="Хүслийн гол зураг"
            setOnClickListener { if(w.imageUris.isNotEmpty()) showWishPhoto(w.imageUris.first(),w.title) else editWish(w) }
        }
        top.addView(photo,LinearLayout.LayoutParams(imageWidth,(resources.displayMetrics.density*188).toInt()).apply { setMargins(0,0,10,0) })
        val details=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_VERTICAL }
        val badge=TextView(this).apply {
            text=if(w.done) "✓  ХҮСЭЛ БИЕЛСЭН" else "✦  МИНИЙ ХҮСЭЛ"
            textSize=11f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFF101327.toInt())
            setPadding(9,6,9,6)
            background=GradientDrawable().apply { cornerRadius=22f; setColor(if(w.done) 0xFF1BAA65.toInt() else 0xFFFFD36A.toInt()) }
        }
        details.addView(badge)
        details.addView(TextView(this).apply {
            text=w.title; textSize=18f; typeface=Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFF5D8.toInt()); setPadding(0,10,0,8)
        })
        details.addView(TextView(this).apply {
            text=w.feeling.ifBlank { "Мөрөөдлөө тодорхойлж, өдөр бүр нэг алхмаар ойртоорой." }
            textSize=12f; setTextColor(0xFFD3CDE7.toInt())
        })
        details.addView(Button(this).apply {
            text="✎  Хүслээ засах"; styleDarkButton(this); setOnClickListener { editWish(w) }
        })
        top.addView(details,LinearLayout.LayoutParams(0,-1,1f))
        featured.addView(top)
        if(w.imageUris.size>1) {
            val imageDots=TextView(this).apply {
                text="▣  ${w.imageUris.size} зураг  •  Зураг дээр дарж томоор үзнэ"
                textSize=11f; setTextColor(0xFFFFD36A.toInt()); gravity=Gravity.CENTER; setPadding(0,8,0,0)
                setOnClickListener { showWishPhoto(w.imageUris.first(),w.title) }
            }
            featured.addView(imageDots)
        }
        val subTabs=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        listOf("☑  Үйлдлийн төлөвлөгөө","▥  Ахицын тэмдэглэл","♡  Талархлын үг","▧  Зураг (${w.imageUris.size}/5)").forEachIndexed { index,label ->
            subTabs.addView(Button(this).apply {
                text=label; textSize=10f
                if(index==0) styleGoldButton(this) else styleAccentButton(this,listOf(0xFF1D4C73.toInt(),0xFF49336F.toInt(),0xFF703D66.toInt())[(index-1).coerceIn(0,2)])
                setOnClickListener {
                    when(index) {
                        0 -> showActionPlanDialog(w)
                        1 -> AlertDialog.Builder(this@MainActivity).setTitle("Ахицын тэмдэглэл")
                            .setMessage("Одоогийн ахиц: $pct%\n\nЗорилго: ${w.goal}\n\nТөлөвлөгөө: ${w.plan}")
                            .setPositiveButton("Хаах",null).show()
                        2 -> AlertDialog.Builder(this@MainActivity).setTitle("Талархлын үг")
                            .setMessage(w.gratitude.ifBlank { "Өнөөдөр хийсэн жижиг алхам бүртээ талархъя. Би зорилгынхоо зүг тууштай урагшилж байна." })
                            .setPositiveButton("Хаах",null).show()
                        3 -> if(w.imageUris.isNotEmpty()) showWishPhoto(w.imageUris.first(),w.title) else editWish(w)
                    }
                }
            },LinearLayout.LayoutParams(0,56,1f).apply { setMargins(2,6,2,6) })
        }
        featured.addView(subTabs)
        list.addView(featured,LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,8,0,10) })

        val plan=section("ЭНЭ ХҮСЛИЙГ БИЕЛҮҮЛЭХ ҮЙЛДЛИЙН ТӨЛӨВЛӨГӨӨ","◎",0xFFFFD36A.toInt())
        val progressRow=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        progressRow.addView(TextView(this).apply {
            text="Нийт ахиц:"; textSize=13f; setTextColor(0xFFE8E2F4.toInt())
        },LinearLayout.LayoutParams(0,-2,1f))
        progressRow.addView(TextView(this).apply {
            text="$pct%"; textSize=19f; typeface=Typeface.DEFAULT_BOLD; setTextColor(if(pct==100) 0xFF39E879.toInt() else 0xFFFFD36A.toInt())
        })
        plan.addView(progressRow)
        plan.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply {
            max=100; progress=pct
            progressTintList=android.content.res.ColorStateList.valueOf(0xFF35E66F.toInt())
            progressBackgroundTintList=android.content.res.ColorStateList.valueOf(0xFF39364F.toInt())
        },LinearLayout.LayoutParams(-1,13).apply { setMargins(0,5,0,8) })
        steps.forEachIndexed { index,step ->
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(0,5,0,5) }
            row.addView(TextView(this).apply {
                text="${index+1}"; textSize=14f; typeface=Typeface.DEFAULT_BOLD; gravity=Gravity.CENTER
                setTextColor(0xFF111327.toInt())
                background=GradientDrawable().apply { shape=GradientDrawable.OVAL; setColor(if(done.contains(index)) 0xFF2EDB77.toInt() else 0xFFFFD36A.toInt()) }
            },LinearLayout.LayoutParams(32,32).apply { setMargins(0,0,9,0) })
            row.addView(TextView(this).apply {
                text=step; textSize=13f; setTextColor(0xFFF2EDFC.toInt())
            },LinearLayout.LayoutParams(0,-2,1f))
            row.addView(TextView(this).apply {
                text=if(done.contains(index)) "✓ Биелсэн" else "Хүлээгдэж буй"
                textSize=10f; typeface=Typeface.DEFAULT_BOLD
                setTextColor(if(done.contains(index)) 0xFF39E879.toInt() else 0xFFFFD36A.toInt())
            })
            row.setOnClickListener { showActionPlanDialog(w) }
            plan.addView(row)
            if(index<steps.lastIndex) plan.addView(View(this).apply { setBackgroundColor(0x554C5275) },LinearLayout.LayoutParams(-1,1))
        }
        plan.addView(Button(this).apply { text="☑  Бүх алхмыг нээх"; styleGoldButton(this); setOnClickListener { showActionPlanDialog(w) } })
        list.addView(plan,LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,0,0,10) })

        val lower=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        val ai=section("AI ҮЙЛДЛИЙН ЗӨВЛӨХ","🤖",0xFFB45BDE.toInt())
        listOf("Сар бүр төлөвлөгөөгөө шинэчлэх","Орлогын нэмэлт эх үүсвэр хайх","Хуримтлал, хөрөнгө оруулалтаа судлах").forEach { tip ->
            ai.addView(TextView(this).apply { text="✓  $tip"; textSize=12f; setTextColor(0xFFECE6F8.toInt()); setPadding(0,5,0,5) })
        }
        ai.setOnClickListener { editWish(w, startAi = true) }
        lower.addView(ai,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(0,0,5,0) })
        val today=section("ӨНӨӨДРИЙН ЖИЖИГ ҮЙЛДЭЛ","▦",0xFFFFD36A.toInt())
        val todayTasks=listOf(w.nextAction.ifBlank { steps.firstOrNull() ?: "Зорилгынхоо нэг жижиг алхмыг хийх" },"Хийсэн ахицаа тэмдэглэх","Маргаашийн нэг алхмыг төлөвлөх")
        todayTasks.forEachIndexed { index,task ->
            today.addView(CheckBox(this).apply {
                text=task; textSize=11f; setTextColor(0xFFF0EBF9.toInt())
                buttonTintList=android.content.res.ColorStateList.valueOf(0xFF35E66F.toInt())
                setOnCheckedChangeListener { _,checked ->
                    prefs.edit().putBoolean("today_${w.id}_$index",checked).apply()
                }
                isChecked=prefs.getBoolean("today_${w.id}_$index",false)
            })
        }
        lower.addView(today,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(5,0,0,0) })
        list.addView(lower,LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,0,0,10) })

        val bottom=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val vision=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(8,16,8,16)
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xFF2852A4.toInt(),0xFF6B3C9A.toInt()))
                .apply { cornerRadius=18f; setStroke(1,0xFFFFD36A.toInt()) }
        }
        vision.addView(TextView(this).apply { text="✦  Мөрөөдлийн самбар"; textSize=12f; typeface=Typeface.DEFAULT_BOLD; setTextColor(-1); gravity=Gravity.CENTER })
        vision.addView(TextView(this).apply { text="Зургууд • Зорилгууд"; textSize=10f; setTextColor(-1); gravity=Gravity.CENTER; setPadding(0,8,0,0) })
        vision.setOnClickListener { tab=3; render() }
        bottom.addView(vision,LinearLayout.LayoutParams(0,100,1f).apply { setMargins(0,0,5,0) })
        val celebrate=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(8,12,8,12)
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xFF39244E.toInt(),0xFF10172D.toInt()))
                .apply { cornerRadius=18f; setStroke(2,if(w.done) 0xFFFFD36A.toInt() else 0xFF7357C8.toInt()) }
        }
        celebrate.addView(TextView(this).apply {
            text=if(w.done) "🏆  ХҮСЭЛ БИЕЛСЭН! 🎉" else "✧  ӨНӨӨДРИЙН УРАМ"
            textSize=14f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFFFFD36A.toInt()); gravity=Gravity.CENTER
        })
        celebrate.addView(TextView(this).apply {
            text=if(w.done) "Баярлалаа! Тууштай үйлдлээрээ хүсэлдээ хүрлээ." else "Би өдөр бүр нэг алхмаар мөрөөдөлдөө ойртож байна."
            textSize=11f; setTextColor(0xFFECE6F8.toInt()); gravity=Gravity.CENTER; setPadding(0,5,0,0)
        })
        bottom.addView(celebrate,LinearLayout.LayoutParams(0,100,1.5f).apply { setMargins(5,0,0,0) })
        list.addView(bottom,LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,0,0,12) })

        val finalActions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        finalActions.addView(Button(this).apply { text="＋  Хүсэл нэмэх"; styleGoldButton(this); setOnClickListener { editWish(null) } },LinearLayout.LayoutParams(0,58,1.2f).apply { setMargins(0,0,4,0) })
        finalActions.addView(Button(this).apply { text="✎  Засах"; styleDarkButton(this); setOnClickListener { editWish(w) } },LinearLayout.LayoutParams(0,58,1f).apply { setMargins(4,0,4,0) })
        finalActions.addView(Button(this).apply { text="◷  Сэрүүлэг"; styleDarkButton(this); setOnClickListener { scheduleFor(w.title,null) } },LinearLayout.LayoutParams(0,58,1f).apply { setMargins(4,0,0,0) })
        list.addView(finalActions)
    }

    private fun showActionPlanDialog(w: Wish) {
        val steps = suggestedActionSteps(w)
        val done = w.completedSteps.filter { it in steps.indices }.toMutableSet()
        val pct = WishProgress.percent(steps.size, w.completedSteps)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18,10,18,8) }
        val summary = TextView(this).apply { text = "ҮЙЛДЛИЙН ТӨЛӨВЛӨГӨӨ  •  " + pct + "%"; textSize = 18f; typeface = Typeface.create("serif", Typeface.BOLD); setTextColor(gold) }
        content.addView(summary)
        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = pct
            progressTintList = android.content.res.ColorStateList.valueOf(0xFF8AD6B3.toInt())
        }
        content.addView(progressBar, LinearLayout.LayoutParams(-1,12).apply { setMargins(0,10,0,12) })
        steps.forEachIndexed { i, step ->
            content.addView(CheckBox(this).apply {
                text = (i + 1).toString() + ".  " + step
                textSize = 14f
                setTextColor(0xFFE9E4FF.toInt())
                isChecked = done.contains(i)
                setPadding(12,12,12,12)
                buttonTintList = android.content.res.ColorStateList.valueOf(0xFF8AD6B3.toInt())
                background = GradientDrawable().apply { cornerRadius = 16f; setColor(0xFF20433B.toInt()) }
                setOnCheckedChangeListener { _, checked ->
                    toggleActionStep(w.id,i,checked)
                    if (checked) done.add(i) else done.remove(i)
                    val updatedPct = WishProgress.percent(steps.size, done.toList())
                    summary.text = "ҮЙЛДЛИЙН ТӨЛӨВЛӨГӨӨ  •  " + updatedPct + "%"
                    progressBar.progress = updatedPct
                }
            }, LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,4,0,4) })
        }
        val dialog = AlertDialog.Builder(this).setTitle(w.title).setView(ScrollView(this).apply { addView(content) })
            .setNeutralButton("Алхмуудаа өөрчлөх") { _, _ -> editActionSteps(load().firstOrNull { it.id == w.id } ?: w) }
            .setPositiveButton("Хаах", null).create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF173D35.toInt(), 0xFF142620.toInt())
            ).apply { cornerRadius = 22f; setStroke(1, 0xFFD5C089.toInt()) })
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.let { styleGoldButton(it) }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.let { styleDarkButton(it) }
        }
        dialog.show()
    }

    private fun renderList() {
        list.removeAllViews()
        if (tab == 4) { renderProfile(); return }
        if (tab == 5) { renderAiImageStudio(); return }
        val featuredWishId = if (tab == 0) load().firstOrNull()?.id else null
        if (tab == 0 && featuredWishId != null) renderMobileHome()
        if (tab == 3) {
            val dreams = load()
            list.addView(TextView(this).apply { text = "✦  МИНИЙ МӨРӨӨДЛИЙН САМБАР"; textSize = 20f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(6,18,6,12) })
            list.addView(Button(this).apply { text = "⬇  Самбарын бүх зургийг утсанд татах"; setOnClickListener { saveAllBoardImages() } })
            if (dreams.isEmpty()) list.addView(TextView(this).apply { text = "Энд таны хүсэл, зорилго, мөрөөдлийн зургууд харагдана. Эхлээд хүсэл нэмээрэй."; setTextColor(muted); textSize = 15f; setPadding(12,20,12,20) })
            dreams.forEach { w ->
                val tile = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12,12,12,12); setBackgroundColor(0xFF171A35.toInt()) }
                val photos = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                w.imageUris.take(5).forEach { uri ->
                    val image = ImageView(this).apply { setImageURI(android.net.Uri.parse(uri)); scaleType = ImageView.ScaleType.CENTER_CROP }
                    photos.addView(image, LinearLayout.LayoutParams(0, 130, 1f).apply { setMargins(3,3,3,8) })
                }
                if (w.imageUris.isNotEmpty()) tile.addView(photos)
                if (w.imageUris.isNotEmpty()) tile.addView(Button(this).apply { text = "⬇  Энэ хүслийн зургийг татах"; setOnClickListener { saveWishImages(w) } })
                tile.addView(TextView(this).apply { text = "✧  ${w.title}"; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(green) })
                tile.addView(TextView(this).apply { text = "Зорилго: ${w.goal.ifBlank { "Тодорхойлоогүй" }}\nТөлөвлөгөө: ${w.plan.ifBlank { "Төлөвлөөгүй" }}\nДараагийн алхам: ${w.nextAction.ifBlank { "Алхам нэмээгүй" }}"; textSize = 13f; setTextColor(muted); setPadding(0,6,0,0) })
                tile.setOnClickListener { editWish(w) }
                val lp = LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,8,0,0); list.addView(tile,lp)
            }
            return
        }
        if (tab == 2) {
            val done = readLessons
            list.addView(TextView(this).apply {
                text="✦  МӨРӨӨДЛӨӨ БОДИТ БОЛГОХ  •  16 ХИЧЭЭЛ"
                textSize=19f; typeface=Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(8,18,8,6)
            })
            list.addView(TextView(this).apply {
                text="${done.size}/16 хичээл үзсэн  •  Хүсэл бичихээс эхлээд бодит үйлдэл болгох хүртэл"
                textSize=13f; setTextColor(muted); setPadding(8,0,8,12)
            })
            val progressBar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply {
                max=16; progress=done.size
                progressTintList=android.content.res.ColorStateList.valueOf(0xFFFFC857.toInt())
            }
            list.addView(progressBar,LinearLayout.LayoutParams(-1,12).apply { setMargins(8,0,8,14) })
            lessons.forEachIndexed { index, lesson ->
                val accent = listOf(0xFF7357C8,0xFF167F78,0xFFB46A42,0xFF176DB5)[index%4].toInt()
                val row=LinearLayout(this).apply {
                    orientation=LinearLayout.VERTICAL; setPadding(14,14,14,13)
                    background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        intArrayOf(0xFF282044.toInt(),0xFF10172D.toInt())
                    ).apply { cornerRadius=20f; setStroke(2,accent) }
                }
                row.addView(TextView(this).apply {
                    text="${if(done.contains(index.toString())) "✓  " else "✦  "}${index+1}. ${lesson.first}"
                    textSize=17f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFFFFDFA0.toInt())
                })
                row.addView(TextView(this).apply {
                    text=lesson.second
                    textSize=14f; setTextColor(0xFFD2CDE3.toInt()); setPadding(0,8,0,8)
                })
                val buttons=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
                buttons.addView(Button(this).apply {
                    text="✧  Хичээл үзэх"; styleAccentButton(this,accent)
                    setOnClickListener { showLessonDetail(index) }
                },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(0,3,4,3) })
                buttons.addView(Button(this).apply {
                    text="⌕  Интернэтээс хайх"; styleAccentButton(this,0xFF414568.toInt())
                    setOnClickListener { openIdeaSearch("https://www.google.com/search?q=", lesson.first + " хүсэл зорилгоо тодорхойлох") }
                },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(4,3,0,3) })
                row.addView(buttons)
                row.setOnClickListener { showLessonDetail(index) }
                list.addView(row,LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,7,0,7) })
            }
            return
        }
        if (tab == 1) {
            declarationDraft = declarationDraft.ifEmpty { prefs.getString("declaration","") ?: "" }
            val declaration = EditText(this).apply { hint="Миний амьдралын тунхаглалыг энд бичнэ…"; minLines=3; setText(declarationDraft); setTextColor(green); addTextChangedListener(SimpleWatcher { declarationDraft = text.toString() }) }
            list.addView(TextView(this).apply { text="МИНИЙ ТУНХАГЛАЛ"; textSize=14f; setTextColor(gold); setPadding(4,12,4,4) })
            list.addView(declaration)
            list.addView(Button(this).apply { text="Тунхаглалыг хадгалах"; setOnClickListener { declarationDraft=declaration.text.toString(); prefs.edit().putString("declaration",declarationDraft).apply(); Toast.makeText(this@MainActivity,"Хадгаллаа",Toast.LENGTH_SHORT).show() } })
        }
        val query = if (tab == 1 || tab == 6) search.text.toString().trim().lowercase() else ""
        if (tab == 6) {
            list.addView(TextView(this).apply {
                text = "✦  БҮХ ХҮСЭЛ"; textSize = 19f; typeface = Typeface.create("serif", Typeface.BOLD); setTextColor(gold); setPadding(8,12,8,10)
            })
            list.addView(Button(this).apply {
                text = "✦ AI-аар шинэ хүсэл бүтээх"
                styleGoldButton(this)
                setOnClickListener { editWish(null, startAi = true) }
            }, LinearLayout.LayoutParams(-1,-2).apply { setMargins(2,2,2,8) })
        }
        val items = load().filter { (query.isEmpty() || it.title.lowercase().contains(query) || it.category.lowercase().contains(query)) && (filter=="Бүгд" || (filter=="Биелсэн" && it.done) || (filter=="Хүлээгдэж буй" && !it.done)) && !(tab == 0 && featuredWishId != null && it.id == featuredWishId) }
        if (tab == 0) {
            list.addView(TextView(this).apply {
                text = if (query.isBlank()) "✦  БУСАД ХҮСЛҮҮД" else "✦  ХАЙЛТЫН ҮР ДҮН"
                textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(6, 10, 6, 8)
            })
        }
        val filters = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        listOf("Бүгд","Хүлээгдэж буй","Биелсэн").forEach { f ->
            filters.addView(Button(this).apply {
                text=f
                if (filter == f) styleGoldButton(this) else styleDarkButton(this)
                textSize=11f
                isSelected = filter == f
                minWidth = 0; minimumWidth = 0
                setOnClickListener { filter=f; renderList() }
            }, LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(2,2,2,6) })
        }
        list.addView(filters)
        if (items.isEmpty()) {
            list.addView(TextView(this).apply {
                text = if (tab == 0 && featuredWishId != null) "Одоогоор өөр хүсэл алга. “Хүсэл нэмэх” товчоор шинэ хүсэл үүсгээрэй." else "Хайлтад тохирох хүсэл олдсонгүй."
                textSize = 14f; setTextColor(muted); setPadding(12, 14, 12, 20)
            })
        }
        items.forEach { w ->
            val palette = when (w.category) {
                "Эрүүл мэнд" -> intArrayOf(0xFF133E37.toInt(), 0xFF102521.toInt(), 0xFF8AD6B3.toInt())
                "Гэр бүл" -> intArrayOf(0xFF482D42.toInt(), 0xFF251C2F.toInt(), 0xFFF0B1CE.toInt())
                "Санхүү", "Ажил, бизнес" -> intArrayOf(0xFF343D28.toInt(), 0xFF1D291F.toInt(), 0xFFFFD36A.toInt())
                "Аялал" -> intArrayOf(0xFF1B3C52.toInt(), 0xFF142539.toInt(), 0xFF91D6EC.toInt())
                else -> intArrayOf(0xFF362C50.toInt(), 0xFF201B36.toInt(), 0xFFD2B9FF.toInt())
            }
            val accent = palette[2]
            val card = LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL; setPadding(14,14,14,16)
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(palette[0], palette[1])
                ).apply { cornerRadius=28f; setStroke(1,accent) }
            }
            val steps = suggestedActionSteps(w)
            val progress = WishProgress.percent(steps.size, w.completedSteps)
            if (w.imageUris.isNotEmpty()) {
                val gallery = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                w.imageUris.take(5).forEach { uriText ->
                    val page = FrameLayout(this).apply {
                        background = GradientDrawable().apply { cornerRadius = 20f; setColor(palette[1]) }
                        clipToOutline = true
                    }
                    val photo = ImageView(this).apply {
                        setImageURI(android.net.Uri.parse(uriText))
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setBackgroundColor(0xFF080A1B.toInt())
                        contentDescription = w.title
                        setOnClickListener { showWishPhoto(uriText, w.title) }
                    }
                    page.addView(photo, FrameLayout.LayoutParams(-1, -1))
                    val caption = TextView(this).apply {
                        text = (if (w.done) "✓  " else "✧  ") + w.title
                        textSize = 16f
                        typeface = Typeface.create("serif", Typeface.BOLD)
                        setTextColor(0xFFFFFFFF.toInt())
                        setPadding(14, 12, 14, 12)
                        setBackgroundColor(0x99080A1B.toInt())
                    }
                    page.addView(caption, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
                    gallery.addView(page, LinearLayout.LayoutParams(
                        maxOf(1, resources.displayMetrics.widthPixels - (resources.displayMetrics.density * 48).toInt()),
                        (resources.displayMetrics.density * 420).toInt()
                    ).apply { setMargins(0, 2, 8, 8) })
                }
                val swipeGallery = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    addView(gallery)
                }
                card.addView(swipeGallery, LinearLayout.LayoutParams(-1, -2))
                swipeGallery.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                    val width = right - left
                    if (width > 0 && width != oldRight - oldLeft) {
                        for (index in 0 until gallery.childCount) {
                            val page = gallery.getChildAt(index)
                            page.layoutParams = page.layoutParams.apply { this.width = width }
                        }
                    }
                }
                if (w.imageUris.size > 1) card.addView(TextView(this).apply {
                    text = "Зураг 1–${w.imageUris.size} / 5  •  Хажуу тийш шударна уу"
                    textSize = 11f; setTextColor(muted); gravity = Gravity.CENTER
                })
            } else {
                card.addView(TextView(this).apply {
                    text = (if (w.done) "✓  " else "✧  ") + w.title
                    textSize = 20f; typeface = Typeface.DEFAULT_BOLD; setTextColor(green)
                    setPadding(0, 18, 0, 18)
                })
            }
            val metaStrip=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(6,8,6,2) }
            metaStrip.addView(TextView(this).apply { text="◎  ${w.category}"; textSize=12f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFFFFD36A.toInt()) },LinearLayout.LayoutParams(0,-2,1f))
            metaStrip.addView(TextView(this).apply { text="◷  ${w.timeline}"; textSize=12f; setTextColor(0xFFC8C0E5.toInt()); gravity=Gravity.END })
            card.addView(metaStrip)
            if (w.feeling.isNotBlank()) card.addView(TextView(this).apply {
                text=w.feeling; textSize=14f; setTextColor(0xFFF0EBE4.toInt()); setPadding(8,8,8,12)
            })
            if (w.nextAction.isNotBlank()) card.addView(TextView(this).apply {
                text="ДАРААГИЙН АЛХАМ\n" + w.nextAction
                textSize=13f; setTextColor(0xFFF0EBE4.toInt()); setPadding(14,12,14,12)
                background = GradientDrawable().apply { cornerRadius=16f; setColor(palette[1]); setStroke(1,accent) }
            })
            card.addView(TextView(this).apply { text="АХИЦ: ${progress}%"; textSize=12f; typeface=Typeface.DEFAULT_BOLD; setTextColor(0xFFFFD36A.toInt()); gravity=Gravity.END; setPadding(0,4,4,2) })
            val bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply { max=100; this.progress=progress; progressTintList=android.content.res.ColorStateList.valueOf(0xFFFFC857.toInt()); progressBackgroundTintList=android.content.res.ColorStateList.valueOf(0xFF48445E.toInt()) }
            card.addView(bar,LinearLayout.LayoutParams(-1,12).apply { setMargins(4,0,4,8) })
            val primaryActions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            primaryActions.addView(Button(this).apply {
                text=if(w.done) "↶ Сэргээх" else "✓ Биелсэн"; styleAccentButton(this,0xFF138A59.toInt())
                setOnClickListener { save(load().map { if(it.id==w.id) it.copy(done=!it.done) else it }); renderList() }
            },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(2,4,3,4) })
            primaryActions.addView(Button(this).apply { text="✎  Засах"; styleAccentButton(this,0xFF176DB5.toInt()); setOnClickListener { editWish(w) } },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(3,4,3,4) })
            primaryActions.addView(Button(this).apply {
                text="▤  Устгах"; styleAccentButton(this,0xFFB83F51.toInt())
                setOnClickListener { AlertDialog.Builder(this@MainActivity).setMessage("Энэ хүслийг устгах уу? Холбогдсон сэрүүлгүүд мөн устна.").setNegativeButton("Болих",null).setPositiveButton("Устгах"){_,_->
                    save(load().filterNot{it.id==w.id})
                    val alarms = getAlarms()
                    val removed = alarms.filter { it.wish == w.title }
                    val manager = getSystemService(ALARM_SERVICE) as AlarmManager
                    removed.forEach { alarm ->
                        val alarmIntent = Intent(this@MainActivity, AlarmReceiver::class.java)
                        val pending = PendingIntent.getBroadcast(this@MainActivity, alarm.id, alarmIntent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                        if (pending != null) manager.cancel(pending)
                    }
                    saveAlarms(alarms.filterNot { it.wish == w.title }); renderList()
                }.show() }
            },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(3,4,2,4) })
            card.addView(primaryActions)
            val secondaryActions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            secondaryActions.addView(Button(this).apply { text="♧  Сэрүүлэг"; styleAccentButton(this,0xFF8B36A8.toInt()); setOnClickListener { scheduleFor(w.title, null) } },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(2,3,3,2) })
            secondaryActions.addView(Button(this).apply { text="☷  Үйлдэл • ${progress}%"; styleAccentButton(this,0xFF414568.toInt()); setOnClickListener { showActionPlanDialog(w) } },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(3,3,3,2) })
            secondaryActions.addView(Button(this).apply { text="G  Google"; styleAccentButton(this,0xFF303A59.toInt()); setOnClickListener { openIdeaSearch("https://www.google.com/search?q=", w.title) } },LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(3,3,2,2) })
            card.addView(secondaryActions)
            card.addView(Button(this).apply {
                text="✦ AI-тай энэ хүслээ ярилцах"
                styleAccentButton(this, palette[0])
                setOnClickListener { editWish(w, startAi = true) }
            }, LinearLayout.LayoutParams(-1,-2).apply { setMargins(2,8,2,0) })
            val lp=LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,10,0,0); list.addView(card,lp)
        }
        if(items.isEmpty()) list.addView(TextView(this).apply { text="Одоогоор хүсэл алга. Шинэ хүсэл нэмээрэй."; textSize=15f; setTextColor(muted); gravity=Gravity.CENTER; setPadding(20,45,20,20) })
    }

    private fun saveWishImageToGallery(uriText: String, wishTitle: String, index: Int): Boolean {
        return try {
            val sourceUri = android.net.Uri.parse(uriText)
            val mime = contentResolver.getType(sourceUri) ?: "image/jpeg"
            val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
            val safeTitle = wishTitle.replace(Regex("[^A-Za-z0-9А-Яа-я_-]"), "_").take(35).ifBlank { "HusliinZurag" }
            val fileName = "${safeTitle}_${index}_${System.currentTimeMillis()}.${extension}"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, mime)
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HusliinSambar")
                    put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val target = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Gallery-д хадгалах боломжгүй")
            try {
                contentResolver.openInputStream(sourceUri).use { input ->
                    requireNotNull(input) { "Эх зургийг уншиж чадсангүй" }
                    contentResolver.openOutputStream(target).use { output ->
                        requireNotNull(output) { "Зураг хадгалах боломжгүй" }
                        input.copyTo(output)
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    val done = android.content.ContentValues().apply { put(android.provider.MediaStore.Images.Media.IS_PENDING, 0) }
                    contentResolver.update(target, done, null, null)
                }
                true
            } catch (error: Exception) {
                contentResolver.delete(target, null, null)
                throw error
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun saveWishImages(wish: Wish) {
        if (wish.imageUris.isEmpty()) {
            Toast.makeText(this, "Энэ хүсэлд хадгалах зураг алга.", Toast.LENGTH_SHORT).show()
            return
        }
        var saved = 0
        wish.imageUris.forEachIndexed { index, uri -> if (saveWishImageToGallery(uri, wish.title, index + 1)) saved++ }
        Toast.makeText(this, "${saved}/${wish.imageUris.size} зураг Gallery → Pictures/HusliinSambar хавтсанд хадгаллаа.", Toast.LENGTH_LONG).show()
    }

    private fun saveAllBoardImages() {
        val all = load().flatMap { wish -> wish.imageUris.mapIndexed { index, uri -> Triple(wish, uri, index + 1) } }
        if (all.isEmpty()) {
            Toast.makeText(this, "Самбар дээр хадгалах зураг алга.", Toast.LENGTH_SHORT).show()
            return
        }
        var saved = 0
        all.forEach { (wish, uri, index) -> if (saveWishImageToGallery(uri, wish.title, index)) saved++ }
        Toast.makeText(this, "${saved}/${all.size} зураг Gallery → Pictures/HusliinSambar хавтсанд хадгаллаа.", Toast.LENGTH_LONG).show()
    }

    private fun openIdeaSearch(baseUrl: String, query: String) {
        try {
            val encoded = java.net.URLEncoder.encode(query, "UTF-8")
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(baseUrl + encoded)))
        } catch (_: Exception) {
            Toast.makeText(this, "Хөтөч нээх боломжгүй байна.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun styleAccentButton(button: Button, fill: Int, text: Int = 0xFFFFFFFF.toInt()) {
        button.setTextColor(text); button.textSize = 12f; button.typeface = Typeface.DEFAULT_BOLD
        button.isAllCaps = false; button.setPadding(7, 10, 7, 10)
        button.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(fill, (fill and 0x00FFFFFF) or 0xCC000000.toInt())
        ).apply { cornerRadius = 18f; setStroke(2, 0x66FFFFFF) }
    }

    private fun styleWishField(field: EditText, accent: Int = 0xFF9B8CFF.toInt()) {
        field.setTextColor(0xFFF7F3FF.toInt())
        field.setHintTextColor(0xFFB9B2D0.toInt())
        field.textSize = 16f
        field.setPadding(14, 13, 14, 13)
        field.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xFF252342.toInt(), 0xFF191B35.toInt())
        ).apply { cornerRadius = 15f; setStroke(1, accent) }
    }

    private fun addWishSection(parent: LinearLayout, icon: String, title: String, color: Int) {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 10, 12, 10)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(color, 0xFF1A1B35.toInt())
            ).apply { cornerRadius = 13f }
        }
        header.addView(TextView(this).apply {
            text = icon
            textSize = 19f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 0, 10, 0)
        })
        header.addView(TextView(this).apply {
            text = title
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFFFFF.toInt())
        })
        parent.addView(header, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 14, 0, 8) })
    }

    private fun showLessonDetail(index: Int) {
        val lesson=lessons[index]
        val content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,10,18,10) }
        content.addView(TextView(this).apply {
            text="✦  ${index+1}-Р ХИЧЭЭЛ"
            textSize=13f; typeface=Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(0,0,0,8)
        })
        content.addView(TextView(this).apply {
            text=lesson.first
            textSize=23f; typeface=Typeface.create("serif", Typeface.BOLD); setTextColor(0xFFFFDFA0.toInt()); setPadding(0,8,0,16)
        })
        val readToggle = Button(this).apply {
            isAllCaps = false
            fun refreshReadState() {
                val read = index.toString() in readLessons
                text = if (read) "✓ Уншсан • Буцаах" else "Уншсан гэж тэмдэглэх"
                if (read) styleDarkButton(this) else styleGoldButton(this)
            }
            refreshReadState()
            setOnClickListener {
                val updated = readLessons.toMutableSet()
                val key = index.toString()
                if (!updated.add(key)) updated.remove(key)
                if (prefs.edit().putStringSet("read_lessons", updated).commit()) {
                    refreshReadState()
                    if (tab == 2) renderList()
                } else Toast.makeText(this@MainActivity, "Уншсан төлөвийг хадгалж чадсангүй.", Toast.LENGTH_SHORT).show()
            }
        }
        content.addView(readToggle, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, 10) })
        content.addView(TextView(this).apply {
            text=lessonDetails[index]
            textSize=16f; setTextColor(0xFFF0ECFA.toInt()); setLineSpacing(7f,1.1f); setPadding(12,14,12,14)
            background = GradientDrawable().apply { cornerRadius=18f; setColor(0xFF233D36.toInt()) }
        })
        val scroll=ScrollView(this).apply { addView(content) }
        val dialog=AlertDialog.Builder(this).setTitle(lesson.first).setView(scroll)
            .setNegativeButton("Хаах",null)
            .setPositiveButton("Интернэтээс дэлгэрүүлэх") { _, _ ->
                openIdeaSearch("https://www.google.com/search?q=", lesson.first + " goal setting practical guide research")
            }.create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF193C33.toInt(),0xFF142620.toInt())
            ).apply { cornerRadius=22f; setStroke(2,0xFFFFD36A.toInt()) })
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.let { styleGoldButton(it) }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.let { styleDarkButton(it) }
        }
        dialog.show()
    }


    private fun validWishChatEndpoint(endpoint: String): Boolean {
        val uri = try { java.net.URI(endpoint) } catch (_: Exception) { return false }
        return uri.scheme == "https" && !uri.host.isNullOrBlank() &&
            uri.userInfo == null && uri.query == null && uri.fragment == null
    }

    private fun showWishChatSettings(onSaved: () -> Unit) {
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 12, 20, 12) }
        val server = EditText(this).apply {
            hint = "HTTPS серверийн хаяг"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
            setText(prefs.getString("wish_chat_server", ""))
            styleWishField(this)
        }
        val token = EditText(this).apply {
            hint = "Серверийн access token"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            styleWishField(this)
        }
        form.addView(TextView(this).apply {
            text = "AI серверийн хаяг болон access token-оо оруулна уу. OpenAI API түлхүүрийг энд оруулахгүй. Хаяг хадгалагдана, token зөвхөн апп ажиллаж байх хугацаанд санагдана."
            textSize = 13f; setTextColor(0xFFD4E8DD.toInt()); setPadding(0,0,0,12)
        })
        form.addView(server); form.addView(token)
        val probeStatus = TextView(this).apply {
            textSize = 13f; setTextColor(0xFFD4E8DD.toInt()); setPadding(0,8,0,8)
        }
        val probe = Button(this).apply { text = "Холболт шалгах"; styleGoldButton(this) }
        form.addView(probe); form.addView(probeStatus)
        val settings = AlertDialog.Builder(this).setTitle("AI холболтын тохиргоо")
            .setView(ScrollView(this).apply { addView(form) })
            .setNegativeButton("Болих", null)
            .setNeutralButton("Холболт салгах") { _, _ ->
                chatSessionEndpoint = ""; chatSessionToken = ""; onSaved()
            }
            .setPositiveButton("Хадгалах", null).create()
        settings.setOnShowListener {
            settings.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val endpoint = server.text.toString().trim().trimEnd('/')
                val secret = token.text.toString().trim()
                if (!validWishChatEndpoint(endpoint)) {
                    server.error = "Зөв HTTPS хаяг оруулна уу."
                    return@setOnClickListener
                }
                if (secret.isBlank() || secret.any { it.isWhitespace() }) {
                    token.error = "Серверийн access token оруулна уу."
                    return@setOnClickListener
                }
                prefs.edit().putString("wish_chat_server", endpoint).apply()
                chatSessionEndpoint = endpoint
                chatSessionToken = secret
                onSaved()
                settings.dismiss()
            }
        }
        probe.setOnClickListener {
            val endpoint = server.text.toString().trim().trimEnd('/')
            val secret = token.text.toString().trim()
            if (!validWishChatEndpoint(endpoint)) {
                server.error = "Зөв HTTPS хаяг оруулна уу."
                return@setOnClickListener
            }
            if (secret.isBlank() || secret.any { it.isWhitespace() }) {
                token.error = "Серверийн access token оруулна уу."
                return@setOnClickListener
            }
            probe.isEnabled = false
            server.isEnabled = false
            token.isEnabled = false
            settings.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
            probeStatus.text = "Серверийн холболтыг шалгаж байна…"
            Thread {
                val message = try {
                    val connection = URL(endpoint + "/v1/wishes/status").openConnection() as HttpURLConnection
                    try {
                        connection.requestMethod = "GET"
                        connection.instanceFollowRedirects = false
                        connection.connectTimeout = 20000
                        connection.readTimeout = 30000
                        connection.setRequestProperty("Authorization", "Bearer " + secret)
                        when (connection.responseCode) {
                            200 -> {
                                val result = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                                if (result.optBoolean("ok") && result.optString("service") == "husliin-sambar-wish-chat" && result.optBoolean("apiConfigured"))
                                    "Сервер, token зөв байна. OpenAI хариултыг чат илгээх үед шалгана."
                                else "Энэ хаяг тохирох AI сервер биш байна."
                            }
                            401, 403 -> "Access token буруу эсвэл зөвшөөрөлгүй байна."
                            404 -> "Серверийн хаяг буруу эсвэл сервер шинэчлэгдээгүй байна."
                            429 -> "Хүсэлт хэт олон байна. Дараа дахин шалгана уу."
                            503 -> "Серверийн OpenAI тохиргоо дутуу байна."
                            else -> "Серверийн холболт амжилтгүй."
                        }
                    } finally { connection.disconnect() }
                } catch (_: Exception) {
                    "Сервертэй холбогдож чадсангүй. Хаяг болон интернэтээ шалгана уу."
                }
                runOnUiThread {
                    if (settings.isShowing) {
                        probe.isEnabled = true; server.isEnabled = true; token.isEnabled = true
                        settings.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                        probeStatus.text = message
                    }
                }
            }.start()
        }
        settings.show()
    }

    private fun validatedWishProposal(proposal: JSONObject, fields: Map<String, EditText>): Map<String, String> {
        val changes = linkedMapOf<String, String>()
        fields.keys.filter { it != "actionSteps" }.forEach { k ->
            val value = proposal.opt(k) as? String
            if (!value.isNullOrBlank() && value.length <= 12000 && value != fields[k]?.text.toString()) changes[k] = value
        }
        val proposedSteps = proposal.optJSONArray("actionSteps")
        if (proposedSteps != null && proposedSteps.length() in 1..50 && fields.containsKey("actionSteps")) {
            val items = (0 until proposedSteps.length()).map { proposedSteps.opt(it) as? String }
            if (items.all { !it.isNullOrBlank() && it.length <= 1000 && !it.contains('\n') && !it.contains('\r') }) {
                val text = items.filterNotNull().joinToString("\n")
                if (text != fields["actionSteps"]?.text.toString()) changes["actionSteps"] = text
            }
        }
        return changes
    }

    private fun openWishConversation(wishId: Long, fields: Map<String, EditText>) {
        val key = "wish_chat_" + wishId.toString()
        val history = try { org.json.JSONArray(prefs.getString(key, "[]") ?: "[]") } catch (_: Exception) { org.json.JSONArray() }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 12, 20, 12) }
        val settingsButton = Button(this).apply { text = "⚙ AI тохиргоо"; styleDarkButton(this) }
        val connectionStatus = TextView(this).apply { textSize = 12f; setTextColor(0xFFD4E8DD.toInt()) }
        fun refreshConnection() {
            connectionStatus.text = if (chatSessionToken.isNotBlank() && validWishChatEndpoint(chatSessionEndpoint))
                "Тохиргоо бэлэн • Холболтыг илгээх үед шалгана" else "AI холболт тохируулаагүй"
        }
        settingsButton.setOnClickListener { showWishChatSettings { refreshConnection() } }
        refreshConnection()
        val transcript = TextView(this).apply { setTextColor(green); textSize = 15f }
        val scroll = ScrollView(this).apply { addView(transcript) }
        val input = EditText(this).apply { hint = "AI-д асуултаа бичнэ үү"; styleWishField(this) }
        val send = Button(this).apply { text = "Илгээх"; styleGoldButton(this) }
        val status = TextView(this).apply { textSize = 12f; setTextColor(0xFFD4E8DD.toInt()); setPadding(0,6,0,6) }
        val disclosure = TextView(this).apply {
            text = "Илгээхэд хүслийн бичвэр болон сүүлийн ярилцлагууд таны тохируулсан серверээр OpenAI API руу дамжина. Нууц мэдээлэл оруулахгүй байхыг анхаарна уу."
            textSize = 12f; setTextColor(0xFFD4E8DD.toInt())
        }
        fun refresh() {
            transcript.text = (0 until history.length()).joinToString("\n\n") { i ->
                val m = history.getJSONObject(i)
                (if (m.optString("role") == "user") "Та: " else "AI: ") + m.optString("content")
            }
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
        layout.addView(settingsButton); layout.addView(connectionStatus); layout.addView(disclosure)
        layout.addView(scroll, LinearLayout.LayoutParams(-1, (180 * resources.displayMetrics.density).toInt()))
        layout.addView(input); layout.addView(status); layout.addView(send)
        val dialog = AlertDialog.Builder(this).setTitle("Хүслийн AI зөвлөх").setView(ScrollView(this).apply { addView(layout) }).setNegativeButton("Хаах", null).create()
        refresh()
        send.setOnClickListener {
            val endpoint = chatSessionEndpoint
            val secret = chatSessionToken
            val question = input.text.toString().trim()
            if (!validWishChatEndpoint(endpoint) || secret.isBlank()) {
                showWishChatSettings { refreshConnection() }
                return@setOnClickListener
            }
            if (question.isBlank()) {
                input.error = "Асуултаа бичнэ үү."
                return@setOnClickListener
            }
            val context = fields.entries.joinToString("\n") { it.key + ": " + it.value.text.toString() }
            if (question.length > 6000) {
                input.error = "Асуулт 6000 тэмдэгтээс хэтрэхгүй байна."
                return@setOnClickListener
            }
            val outgoing = org.json.JSONArray()
            // Keep full exchanges within the server's request budget; the local history remains intact.
            val tail = mutableListOf<JSONObject>()
            var budget = 90000
            for (i in history.length() - 2 downTo maxOf(0, history.length() - 38) step 2) {
                val first = history.getJSONObject(i)
                val second = history.getJSONObject(i + 1)
                val cost = first.toString().length + second.toString().length
                if (cost > budget) break
                budget -= cost
                tail.add(0, second)
                tail.add(0, first)
            }
            tail.forEach { outgoing.put(it) }
            outgoing.put(JSONObject().put("role", "user").put("content", ("Асуулт: " + question + "\nХүслийн одоогийн мэдээлэл:\n" + context).take(12000)))
            send.isEnabled = false
            status.text = "AI хариулж байна…"
            input.isEnabled = false
            settingsButton.isEnabled = false
            dialog.setCancelable(false)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).isEnabled = false
            Thread {
                try {
                    val connection = URL(endpoint + "/v1/wishes/chat").openConnection() as HttpURLConnection
                    val result = try {
                        connection.requestMethod = "POST"
                        connection.instanceFollowRedirects = false
                        connection.connectTimeout = 20000
                        connection.readTimeout = 75000
                        connection.doOutput = true
                        connection.setRequestProperty("Authorization", "Bearer " + secret)
                        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        connection.outputStream.use { it.write(JSONObject().put("messages", outgoing).toString().toByteArray(Charsets.UTF_8)) }
                        if (connection.responseCode !in 200..299) throw IllegalStateException("HTTP " + connection.responseCode)
                        JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                    } finally { connection.disconnect() }
                    val reply = result.getString("reply")
                    runOnUiThread {
                        history.put(JSONObject().put("role", "user").put("content", question.take(12000)))
                        history.put(JSONObject().put("role", "assistant").put("content", reply.take(12000)))
                        prefs.edit().putString(key, history.toString()).apply()
                        if (dialog.isShowing) {
                            input.setText(""); refresh(); send.isEnabled = true
                            input.isEnabled = true
                            settingsButton.isEnabled = true
                            status.text = "Хариулт ирлээ."
                            dialog.setCancelable(true)
                            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).isEnabled = true
                            val proposal = result.optJSONObject("proposal")
                            if (proposal != null) {
                                val changes = validatedWishProposal(proposal, fields)
                                val labels = mapOf("title" to "Хүсэл", "goal" to "Зорилго", "timeline" to "Хугацаа", "plan" to "Төлөвлөгөө", "nextAction" to "Дараагийн үйлдэл", "feeling" to "Мэдрэмж", "actionSteps" to "Үйлдлийн алхмууд")
                                if (changes.isNotEmpty()) AlertDialog.Builder(this)
                                    .setTitle("AI санал — зөвшөөрөх үү?")
                                    .setMessage(changes.entries.joinToString("\n\n") { (k, v) -> (labels[k] ?: k) + ":\n" + v })
                                    .setNegativeButton("Хэвээр үлдээх", null)
                                    .setPositiveButton("Засварын талбарт оруулах") { _, _ ->
                                        changes.forEach { (k, v) -> fields[k]?.setText(v) }
                                    }.show()
                            }
                        }
                    }
                } catch (_: Exception) {
                    runOnUiThread {
                        send.isEnabled = true
                        input.isEnabled = true
                        settingsButton.isEnabled = true
                        status.text = "Холболт амжилтгүй. Серверийн хаяг, token болон интернетээ шалгана уу."
                        dialog.setCancelable(true)
                        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).isEnabled = true
                        if (dialog.isShowing) Toast.makeText(this, "AI холболт амжилтгүй. Дахин оролдоно уу.", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }
        dialog.show()
    }

    // Existing alarms are title-based. Relink only an unambiguous wish; do not modify another wish's alarms.
    private fun syncEditedWishAlarms(previous: Wish, updated: Wish, before: List<Wish>) {
        if (previous.title == updated.title && previous.gratitude == updated.gratitude) return
        val matching = getAlarms()
        if (matching.none { it.wish == previous.title }) return
        if (before.count { it.title == previous.title } != 1 ||
            before.any { it.id != previous.id && it.title == updated.title }) {
            Toast.makeText(this, "Ижил нэртэй хүсэл байгаа тул сэрүүлгийн холбоосыг гараар нягтална уу.", Toast.LENGTH_LONG).show()
            return
        }
        // Receiver reads saved data at firing time, so the existing schedule is not shifted.
        saveAlarms(matching.map {
            if (it.wish == previous.title) it.copy(wish = updated.title, gratitude = updated.gratitude) else it
        })
    }

    private fun editWish(old: Wish?, startAi: Boolean = false) {
        val editingWishId = old?.id ?: System.currentTimeMillis()
        val originalSteps = old?.let { suggestedActionSteps(it) } ?: emptyList()
        val stepsEditor = EditText(this).apply {
            hint = "Нэг мөрөнд нэг алхам"
            minLines = 4
            setText(originalSteps.joinToString("\n"))
            styleWishField(this, 0xFF8AD6B3.toInt())
        }
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,10,18,12) }
        val title=EditText(this).apply { hint="Хүслийн нэрээ бичээрэй…"; setText(old?.title ?: ""); styleWishField(this, 0xFFFFC857.toInt()) }
        val category=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Эрүүл мэнд","Гэр бүл","Санхүү","Ажил, бизнес","Аялал","Суралцах","Хувь хүний хөгжил","Бусад")); setSelection(listOf("Эрүүл мэнд","Гэр бүл","Санхүү","Ажил, бизнес","Аялал","Суралцах","Хувь хүний хөгжил","Бусад").indexOf(old?.category).coerceAtLeast(0)) }
        val timeline=EditText(this).apply { hint="Жишээ: 2027 оны зун"; setText(old?.timeline ?: ""); styleWishField(this, 0xFF49C6B5.toInt()) }
        val feeling=EditText(this).apply { hint="Биелэхэд ямар мэдрэмж төрөх вэ?"; setText(old?.feeling ?: ""); minLines=2; styleWishField(this, 0xFFB28CFF.toInt()) }
        val goal=EditText(this).apply { hint="Энэ хүслийн хүрэх зорилго"; setText(old?.goal ?: ""); minLines=2; styleWishField(this, 0xFFFFC857.toInt()) }
        val plan=EditText(this).apply { hint="Зорилгод хүрэх төлөвлөгөө"; setText(old?.plan ?: ""); minLines=2; styleWishField(this, 0xFF49C6B5.toInt()) }
        val nextAction=EditText(this).apply { hint="Одоо хийх дараагийн жижиг алхам"; setText(old?.nextAction ?: ""); styleWishField(this, 0xFFFF8C9E.toInt()) }
        val gratitude=EditText(this).apply { hint="Өөртөө хэлэх талархлын үг…"; setText(old?.gratitude ?: ""); minLines=3; styleWishField(this, 0xFFFFB86B.toInt()) }
        editingImageUris = (old?.imageUris ?: emptyList()).toMutableList()
        imageStatusView = TextView(this).apply {
            text = "📷  ХҮСЛИЙН ЗУРАГ: ${editingImageUris.size}/5"
            textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(0,12,0,6)
        }
        val pickImages = Button(this).apply {
            text = if (editingImageUris.isEmpty()) "＋  Энэ хүсэлд зураг нэмэх (1–5)" else "＋  Зураг нэмэх / солих (5 хүртэл)"
            styleGoldButton(this)
            setOnClickListener {
                if (editingImageUris.size >= 5) {
                    Toast.makeText(this@MainActivity, "Нэг хүсэлд хамгийн ихдээ 5 зураг нэмнэ.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/jpeg", "image/png", "image/webp"))
                }
                startActivityForResult(intent, imagePickerRequest)
            }
        }
        box.addView(TextView(this).apply {
            text = "✦  МӨРӨӨДЛӨӨ ӨНГӨЛӨЕ"
            textSize = 21f; typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(0xFFFFD36A.toInt()); setPadding(4, 8, 4, 12)
        })
        box.addView(TextView(this).apply {
            text = "ЗУРАГ НЭМЭХ • НЭГ ХҮСЭЛД 1–5 ЗУРАГ"
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(gold); setPadding(0,14,0,4)
        })
        addWishSection(box, "✦", "CHATGPT ЗӨВЛӨХ", 0xFF7357C8.toInt())
        box.addView(Button(this).apply {
            text = "✦ Апп дотор AI-тай ярилцах"
            styleAccentButton(this, 0xFF167F78.toInt())
            setOnClickListener {
                openWishConversation(editingWishId, mapOf("title" to title, "goal" to goal, "timeline" to timeline, "plan" to plan, "nextAction" to nextAction, "feeling" to feeling, "actionSteps" to stepsEditor))
            }
        })

        box.addView(Button(this).apply {
            text = "✦ ChatGPT-тэй хүслээ ярилцах"
            styleAccentButton(this, 0xFF7357C8.toInt())
            setOnClickListener {
                val prompt = "Миний хүсэл: " + title.text + "\nЗорилго: " + goal.text + "\nХугацаа: " + timeline.text + "\nТөлөвлөгөө: " + plan.text + "\nМэдрэмж: " + feeling.text + "\nДараагийн алхам: " + nextAction.text + "\nТалархал: " + gratitude.text + "\nНадаас тодруулах асуулт асууж, бодитой зорилго, алхмууд боловсруул. Зөвшөөрсний дараа title, timeline, feeling, goal, plan, nextAction, gratitude гэсэн текстэн түлхүүр, actionSteps гэсэн текстийн массивтай JSON объект гарга. Хоосон эсвэл өөрчлөхгүй талбарыг бүү оруул."
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, prompt) }
                startActivity(Intent.createChooser(send, "ChatGPT сонгоно уу"))
            }
        })
        box.addView(Button(this).apply {
            text = "↙ ChatGPT хариулт оруулах"
            styleAccentButton(this, 0xFF167F78.toInt())
            setOnClickListener {
                val input = EditText(this@MainActivity).apply { hint = "JSON хариултаа хуулж оруулна"; minLines = 5; styleWishField(this) }
                val dialog = AlertDialog.Builder(this@MainActivity).setTitle("Хариултыг шалгаж оруулах").setView(input).setNegativeButton("Болих", null).setPositiveButton("Оруулах", null).create()
                dialog.show()
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    try {
                        val raw = input.text.toString().trim()
                        val json = org.json.JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
                        val fields = mapOf("title" to title, "timeline" to timeline, "feeling" to feeling, "goal" to goal, "plan" to plan, "nextAction" to nextAction, "gratitude" to gratitude, "actionSteps" to stepsEditor)
                        val changes = validatedWishProposal(json, fields)
                        if (changes.isEmpty()) {
                            input.error = "Шинэ эсвэл зөв бүтэцтэй мэдээлэл олдсонгүй."
                            return@setOnClickListener
                        }
                        val labels = mapOf("title" to "Хүсэл", "timeline" to "Хугацаа", "feeling" to "Мэдрэмж", "goal" to "Зорилго", "plan" to "Төлөвлөгөө", "nextAction" to "Дараагийн алхам", "gratitude" to "Талархал", "actionSteps" to "Үйлдлийн алхмууд")
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Өөрчлөлтөө нягтална уу")
                            .setMessage(changes.entries.joinToString("\n\n") { (key, value) -> (labels[key] ?: key) + ":\n" + value })
                            .setNegativeButton("Болих", null)
                            .setPositiveButton("Засварын талбарт оруулах") { _, _ ->
                                changes.forEach { (key, value) -> fields[key]?.setText(value) }
                                dialog.dismiss()
                                Toast.makeText(this@MainActivity, "Бичвэрээ шалгаад Хадгалах дарна уу.", Toast.LENGTH_LONG).show()
                            }.show()
                    } catch (_: Exception) { input.error = "JSON хариултаа бүтнээр нь оруулна уу." }
                }
            }
        })
        box.addView(pickImages)
        box.addView(Button(this).apply {
            text = "－  Сонгосон зургаас хасах"
            styleDarkButton(this)
            setOnClickListener {
                if (editingImageUris.isEmpty()) Toast.makeText(this@MainActivity, "Хасах зураг алга байна.", Toast.LENGTH_SHORT).show()
                else AlertDialog.Builder(this@MainActivity).setTitle("Хасах зургаа сонгоно уу")
                    .setItems(editingImageUris.mapIndexed { index, _ -> "${index + 1}. Зураг" }.toTypedArray()) { _, which ->
                        // Editing is a draft. Do not revoke a URI grant that the saved wish or another
                        // wish may still use, including when the user cancels this edit.
                        editingImageUris.removeAt(which)
                        imageStatusView?.text = "📷  ХҮСЛИЙН ЗУРАГ: ${editingImageUris.size}/5"
                        renderEditingImagePreviews()
                    }.setNegativeButton("Болих", null).show()
            }
        })
        box.addView(imageStatusView)
        imagePreviewContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(imagePreviewContainer)
        renderEditingImagePreviews()
        addWishSection(box, "✧", "ХҮСЭЛ БА МЭДРЭМЖ", 0xFF7357C8.toInt())
        box.addView(title)
        box.addView(TextView(this).apply { text="Ангиллаа сонго"; textSize=12f; setTextColor(0xFFB8B5D0.toInt()); setPadding(4,8,4,2) })
        box.addView(category)
        box.addView(timeline); box.addView(feeling)
        addWishSection(box, "◎", "ЗОРИЛГО • ТӨЛӨВЛӨГӨӨ • АЛХАМ", 0xFF167F78.toInt())
        box.addView(goal); box.addView(plan); box.addView(nextAction)
        addWishSection(box, "✓", "ҮЙЛДЛИЙН АЛХМУУД", 0xFF167F78.toInt())
        box.addView(stepsEditor)
        addWishSection(box, "♡", "ТАЛАРХЛЫН ҮГ", 0xFFB46A42.toInt())
        box.addView(gratitude)
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            addView(box)
        }
        val editorDialog = AlertDialog.Builder(this).setTitle(if(old==null) "✦  ШИНЭ ХҮСЭЛ" else "✦  ХҮСЛЭЭ УРЛАХ")
            .setView(scroll).setNegativeButton("Болих",null).setPositiveButton("Хадгалах"){_,_->
            val name=title.text.toString().trim()
            if(name.isNotEmpty()) {
                val all=load()
                val editedSteps = stepsEditor.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
                val changedSteps = editedSteps != originalSteps && editedSteps.isNotEmpty()
                val completedTexts = originalSteps.indices.filter { it in (old?.completedSteps ?: emptyList()) }.map { originalSteps[it] }.toMutableList()
                val completed = if (changedSteps) editedSteps.indices.filter { index ->
                    val match = completedTexts.indexOf(editedSteps[index])
                    if (match >= 0) { completedTexts.removeAt(match); true } else false
                } else old?.completedSteps ?: emptyList()
                val item=Wish(editingWishId,name,category.selectedItem.toString(),timeline.text.toString().ifBlank{"Тодорхойгүй"},feeling.text.toString(),old?.done ?: false, editingImageUris.take(5).toList(), goal.text.toString(), plan.text.toString(), nextAction.text.toString(), gratitude.text.toString(), if (changedSteps) editedSteps else old?.actionSteps ?: emptyList(), completed)
                val before = all.toList()
                if(old==null) all.add(item) else { val idx=all.indexOfFirst{it.id==old.id}; if(idx>=0) all[idx]=item }
                save(all)
                if (old != null) syncEditedWishAlarms(old, item, before)
                renderList()
            }
        }.create()
        editorDialog.setOnShowListener {
            editorDialog.window?.setBackgroundDrawable(GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF193C33.toInt(), 0xFF142620.toInt())
            ).apply { cornerRadius = 24f; setStroke(2, 0xFFFFD36A.toInt()) })
            editorDialog.getButton(AlertDialog.BUTTON_POSITIVE)?.let { styleGoldButton(it) }
            editorDialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.let { styleDarkButton(it) }
        }
        editorDialog.show()
        if (startAi) openWishConversation(editingWishId, mapOf("title" to title, "goal" to goal, "timeline" to timeline, "plan" to plan, "nextAction" to nextAction, "feeling" to feeling, "actionSteps" to stepsEditor))
        editorDialog.window?.setBackgroundDrawable(GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF193C33.toInt(), 0xFF142620.toInt())
        ).apply { cornerRadius = 24f; setStroke(2, 0xFFFFD36A.toInt()) })
    }

    private fun renderEditingImagePreviews() {
        val target = imagePreviewContainer ?: return
        target.removeAllViews()
        target.orientation = LinearLayout.HORIZONTAL
        editingImageUris.forEachIndexed { index, value ->
            val tile = FrameLayout(this).apply {
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF30264F.toInt(), 0xFF17172D.toInt())
                ).apply { cornerRadius=14f; setStroke(1,0xFFFFD36A.toInt()) }
            }
            val photo = ImageView(this).apply {
                setImageURI(android.net.Uri.parse(value)); scaleType=ImageView.ScaleType.CENTER_CROP
                setOnClickListener { showWishPhoto(value, "Зураг ${index+1}") }
            }
            tile.addView(photo,FrameLayout.LayoutParams(-1,-1))
            val remove = Button(this).apply {
                text="－"; textSize=12f; setTextColor(0xFFFFFFFF.toInt())
                background=GradientDrawable().apply { shape=GradientDrawable.OVAL; setColor(0xFFE34B64.toInt()) }
                setPadding(0,0,0,0)
                setOnClickListener {
                    val removed=editingImageUris.removeAt(index)
                    try { contentResolver.releasePersistableUriPermission(android.net.Uri.parse(removed),Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_:Exception) {}
                    imageStatusView?.text="📷  ХҮСЛИЙН ЗУРАГ: ${editingImageUris.size}/5"
                    renderEditingImagePreviews()
                }
            }
            tile.addView(remove,FrameLayout.LayoutParams(34,34,Gravity.TOP or Gravity.END))
            target.addView(tile,LinearLayout.LayoutParams(92,112).apply { setMargins(0,4,8,6) })
        }
        if(editingImageUris.size<5) {
            val addTile=Button(this).apply {
                text="＋"; textSize=28f; setTextColor(0xFFFFD36A.toInt())
                background=GradientDrawable().apply { cornerRadius=14f; setColor(0xFF24213F.toInt()); setStroke(2,0xFFFFD36A.toInt()) }
                setOnClickListener { if(editingImageUris.size<5) {
                    val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="image/*"; putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true) }
                    startActivityForResult(intent,imagePickerRequest)
                } }
            }
            target.addView(addTile,LinearLayout.LayoutParams(92,112).apply { setMargins(0,4,8,6) })
        }
    }

    private fun readZipEntryLimited(input: java.io.InputStream, maxBytes: Long): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) { "Нөөц файл хэт том байна." }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == faceEditBaseImageRequest) {
            val uri = data.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("face_edit_base_uri", uri.toString()).apply()
                Toast.makeText(this, "Эх зураг сонгогдлоо. AI зураг хэсэгт буцаж нүүр солихыг эхлүүлнэ үү.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Зургийн хандалт хадгалж чадсангүй: ${e.message}", Toast.LENGTH_LONG).show()
            }
            return
        }
        if (requestCode == faceProfilePerson2Request || requestCode == faceProfilePerson3Request) {
            val key = if (requestCode == faceProfilePerson2Request) "face_profile_person2_uri" else "face_profile_person3_uri"
            val chosen = mutableListOf<android.net.Uri>()
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) chosen.add(clip.getItemAt(i).uri)
            } ?: data.data?.let { chosen.add(it) }
            if (chosen.isEmpty()) return
            try {
                val previous = getGalleryFaceProfileUris(key)
                val combined = (previous + chosen.map { it.toString() }).distinct().take(5)
                combined.forEach { value ->
                    try { contentResolver.takePersistableUriPermission(android.net.Uri.parse(value), Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                }
                prefs.edit().putString(key, JSONArray(combined).toString()).apply()
                val skipped = (previous.size + chosen.distinct().size - combined.size).coerceAtLeast(0)
                Toast.makeText(this, "Нүүрний лавлах зураг ${combined.size}/5 хадгалагдлаа." + if (skipped > 0) " Дээд хэмжээ 5 зураг." else "", Toast.LENGTH_SHORT).show()
                renderProfile()
            } catch (e: Exception) {
                Toast.makeText(this, "Зургийн зөвшөөрөл хадгалж чадсангүй: ${e.message}", Toast.LENGTH_LONG).show()
            }
            return
        }
        if (requestCode == backupExportRequest) {
            try {
                contentResolver.openOutputStream(data.data!!)?.use { output ->
                    ZipOutputStream(output).use { zip ->
                        val backup = createBackup()
                        val wishes = backup.optJSONArray("wishes") ?: JSONArray()
                        for (i in 0 until wishes.length()) {
                            val wish = wishes.optJSONObject(i) ?: continue
                            val oldUris = wish.optJSONArray("imageUris") ?: JSONArray()
                            val savedPaths = JSONArray()
                            val imageMeta = JSONArray()
                            for (j in 0 until oldUris.length()) {
                                try {
                                    val uri = android.net.Uri.parse(oldUris.optString(j))
                                    val mime = contentResolver.getType(uri) ?: "image/jpeg"
                                    val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "img"
                                    var displayName = "husliin_" + wish.optLong("id") + "_" + j + "." + extension
                                    contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                                        if (cursor.moveToFirst()) displayName = cursor.getString(0) ?: displayName
                                    }
                                    val entryName = "photos/" + wish.optLong("id") + "_" + j + "." + extension
                                    val input = contentResolver.openInputStream(uri) ?: continue
                                    zip.putNextEntry(ZipEntry(entryName))
                                    input.use { it.copyTo(zip) }
                                    zip.closeEntry()
                                    savedPaths.put("backup:" + entryName)
                                    imageMeta.put(JSONObject().put("mimeType", mime).put("displayName", displayName))
                                } catch (_: Exception) { }
                            }
                            wish.put("imageUris", savedPaths)
                            wish.put("imageMeta", imageMeta)
                        }
                        zip.putNextEntry(ZipEntry("backup.json"))
                        zip.write(backup.toString(2).toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                } ?: error("Файл хадгалах боломжгүй")
                Toast.makeText(this, "Зураг болон мэдээлэлтэй нөөц файл хадгалагдлаа.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) { Toast.makeText(this, "Нөөц хадгалахад алдаа гарлаа: " + e.message, Toast.LENGTH_LONG).show() }
            return
        }
        if (requestCode == backupImportRequest) {
            AlertDialog.Builder(this).setTitle("Нөөцөөс сэргээх")
                .setMessage("Одоогийн хүсэл, сэрүүлэг болон тохиргоог нөөц файл дахь мэдээллээр солих уу?")
                .setNegativeButton("Болих", null).setPositiveButton("Сэргээх") { _, _ ->
                    val staged = linkedMapOf<String, ByteArray>()
                    val createdUris = mutableListOf<android.net.Uri>()
                    try {
                        var backupJson: JSONObject? = null
                        var totalBytes = 0L
                        ZipInputStream(contentResolver.openInputStream(data.data!!) ?: error("Файл уншигдсангүй")).use { zip ->
                            while (true) {
                                val entry = zip.nextEntry ?: break
                                if (!entry.isDirectory) {
                                    when {
                                        entry.name == "backup.json" -> {
                                            require(backupJson == null) { "Нөөц файлд давхар backup.json байна." }
                                            backupJson = JSONObject(readZipEntryLimited(zip, 5L * 1024 * 1024).toString(Charsets.UTF_8))
                                        }
                                        entry.name.startsWith("photos/") && !entry.name.contains("..") && !entry.name.startsWith("/") -> {
                                            require(staged.size < 250) { "Зургийн тоо хэт олон байна." }
                                            val bytes = readZipEntryLimited(zip, 15L * 1024 * 1024)
                                            totalBytes += bytes.size
                                            require(totalBytes <= 60L * 1024 * 1024) { "Нийт зургийн хэмжээ 60 MB-аас их байна." }
                                            staged[entry.name] = bytes
                                        }
                                    }
                                }
                                zip.closeEntry()
                            }
                        }
                        val restored = backupJson ?: error("Нөөц файл дотор backup.json алга")
                        require(restored.optString("app") == "HusliinSambar") { "Энэ аппын нөөц файл биш байна." }
                        require(restored.optInt("backupVersion", 1) in 1..2) { "Нөөц файлын хувилбар дэмжигдэхгүй байна." }
                        val wishes = restored.optJSONArray("wishes") ?: error("Хүслийн мэдээлэл алга.")
                        val alarms = restored.optJSONArray("alarms") ?: JSONArray()
                        require(wishes.length() <= 500 && alarms.length() <= 200) { "Нөөц файл дахь мэдээллийн тоо хэт их байна." }
                        val wishIds = mutableSetOf<Long>()
                        for (i in 0 until wishes.length()) {
                            val wish = wishes.optJSONObject(i) ?: error("Хүслийн мэдээлэл гэмтсэн байна.")
                            val wishId = wish.optLong("id", -1L)
                            require(wishId > 0L && wishIds.add(wishId) && wish.optString("title").isNotBlank()) {
                                "Хүслийн дугаар давхардсан эсвэл нэр, дугаар буруу байна."
                            }
                            val refs = wish.optJSONArray("imageUris") ?: JSONArray()
                            require(refs.length() <= 5) { "Нэг хүсэлд 5-аас олон зураг байна." }
                            for (j in 0 until refs.length()) {
                                val value = refs.optString(j)
                                require(value.isNotBlank()) { "Зургийн холбоос хоосон байна." }
                                if (value.startsWith("backup:")) {
                                    val entryName = value.removePrefix("backup:")
                                    require(entryName.startsWith("photos/") && !entryName.contains("..") && staged.containsKey(entryName)) { "Нөөц файлд зураг дутуу байна: " + entryName }
                                }
                            }
                        }
                        val alarmIds = mutableSetOf<Int>()
                        for (i in 0 until alarms.length()) {
                            val alarm = alarms.optJSONObject(i) ?: error("Сэрүүлгийн мэдээлэл гэмтсэн байна.")
                            val alarmId = alarm.optInt("id", -1)
                            require(alarmId > 0 && alarmIds.add(alarmId) && alarm.optInt("hour", -1) in 0..23 && alarm.optInt("minute", -1) in 0..59) {
                                "Сэрүүлгийн дугаар давхардсан эсвэл цаг буруу байна."
                            }
                            require(!alarm.has("hourly") || alarm.opt("hourly") is Boolean) { "Сэрүүлгийн давтамж буруу байна." }
                            val repeatDays = alarm.optJSONArray("repeatDays")
                            if (repeatDays != null) {
                                val days = (0 until repeatDays.length()).map { repeatDays.optInt(it, -1) }
                                require(days.distinct().size == days.size && days.all { it in 1..7 }) {
                                    "Сэрүүлгийн давтах өдрүүд буруу байна."
                                }
                            }
                            require(alarm.optString("wish").isNotBlank() && alarm.optString("gratitude").length <= 2000) {
                                "Сэрүүлгийн хүсэл эсвэл талархлын үг буруу байна."
                            }
                        }
                        for (i in 0 until wishes.length()) {
                            val wish = wishes.getJSONObject(i)
                            val refs = wish.optJSONArray("imageUris") ?: JSONArray()
                            val meta = wish.optJSONArray("imageMeta")
                            val newUris = JSONArray()
                            for (j in 0 until refs.length()) {
                                val value = refs.optString(j)
                                if (value.startsWith("backup:")) {
                                    val entryName = value.removePrefix("backup:")
                                    val metadata = meta?.optJSONObject(j)
                                    val mime = metadata?.optString("mimeType")?.takeIf { it.contains("/") && !it.contains("..") } ?: "image/jpeg"
                                    val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
                                    val safeName = metadata?.optString("displayName")?.substringAfterLast("/")?.substringAfterLast("\\")?.takeIf { it.isNotBlank() && it.length <= 120 } ?: ("husliin_sambar_" + wish.optLong("id") + "_" + j + "." + ext)
                                    val values = android.content.ContentValues().apply {
                                        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, safeName)
                                        put(android.provider.MediaStore.Images.Media.MIME_TYPE, mime)
                                        if (android.os.Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HusliinSambar")
                                    }
                                    val imageUri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Зургийг хадгалах боломжгүй байна.")
                                    createdUris.add(imageUri)
                                    contentResolver.openOutputStream(imageUri)?.use { it.write(staged.getValue(entryName)) } ?: error("Зургийн файл бичигдсэнгүй.")
                                    newUris.put(imageUri.toString())
                                } else if (value.isNotBlank()) newUris.put(value)
                            }
                            wish.put("imageUris", newUris)
                            wish.remove("imageMeta")
                        }
                        restoreBackup(restored)
                        Toast.makeText(this, "Зураг болон мэдээллийг сэргээлээ.", Toast.LENGTH_LONG).show()
                        render()
                    } catch (e: Exception) {
                        createdUris.forEach { try { contentResolver.delete(it, null, null) } catch (_: Exception) {} }
                        Toast.makeText(this, "Нөөц сэргээсэнгүй. Одоогийн мэдээлэл хэвээр үлдлээ. " + e.message, Toast.LENGTH_LONG).show()
                    }
                }.show()
            return
        }
        if (requestCode != imagePickerRequest) return
        val chosen = mutableListOf<android.net.Uri>()
        data.clipData?.let { clip -> for (i in 0 until clip.itemCount) chosen.add(clip.getItemAt(i).uri) } ?: data.data?.let { chosen.add(it) }
        val existing = editingImageUris.toSet()
        val newUris = chosen.distinct().filterNot { it.toString() in existing }
        val availableSlots = (5 - editingImageUris.size).coerceAtLeast(0)
        newUris.take(availableSlots).forEach { uri ->
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            editingImageUris.add(uri.toString())
        }
        imageStatusView?.text = "📷  ХҮСЛИЙН ЗУРАГ: " + editingImageUris.size + "/5"
        renderEditingImagePreviews()
        if (newUris.size > availableSlots) {
            Toast.makeText(this, "Нэг хүсэлд хамгийн ихдээ 5 зураг нэмнэ.", Toast.LENGTH_SHORT).show()
        }
    }
    private val backupExportRequest = 5101
    private val backupImportRequest = 5102

    private fun chatBackupSnapshot(): Map<String, String> =
        prefs.all.mapNotNull { (key, value) ->
            if (key.startsWith("wish_chat_") && key.removePrefix("wish_chat_").toLongOrNull() != null && value is String)
                key to value else null
        }.toMap()

    private fun createBackup(): JSONObject {
        val wishes = JSONArray(prefs.getString("wishes_json", "[]"))
        val alarms = JSONArray(prefs.getString("alarms_json", "[]"))
        val chats = JSONObject()
        chatBackupSnapshot().forEach { (key, value) -> chats.put(key.removePrefix("wish_chat_"), JSONArray(value)) }
        return JSONObject()
            .put("app", "HusliinSambar")
            .put("backupVersion", 2)
            .put("wishChats", chats)
            .put("exportedAt", System.currentTimeMillis())
            .put("wishes", wishes)
            .put("alarms", alarms)
            .put("declaration", prefs.getString("declaration", ""))
            .put("readLessons", JSONArray(readLessons.toList()))
    }

    private fun exportBackup() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(Intent.EXTRA_TITLE, "Husliin-Sambar-backup.zip")
        }
        startActivityForResult(intent, backupExportRequest)
    }

    private fun importBackup() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
        }
        startActivityForResult(intent, backupImportRequest)
    }

    private fun restoreBackup(root: JSONObject) {
        require(root.optString("app") == "HusliinSambar") { "Энэ аппын нөөц файл биш байна" }
        val wishes = root.optJSONArray("wishes") ?: JSONArray()
        val alarms = root.optJSONArray("alarms") ?: JSONArray()

        // Keep a complete snapshot so a scheduling or persistence failure can restore the
        // previous data and recreate its alarms instead of leaving a half-restored app.
        val oldWishes = prefs.getString("wishes_json", "[]") ?: "[]"
        val oldAlarms = prefs.getString("alarms_json", "[]") ?: "[]"
        val oldDeclaration = prefs.getString("declaration", "") ?: ""
        val oldReadLessons = prefs.getStringSet("read_lessons", emptySet())?.toSet() ?: emptySet()
        val oldAlarmItems = JSONArray(oldAlarms)
        val newAlarmItems = alarms
        val oldChats = chatBackupSnapshot()
        val importedChats = linkedMapOf<String, String>()
        val rawChats = root.opt("wishChats")
        require(rawChats == null || rawChats is JSONObject) { "AI түүхийн бүтэц буруу байна." }
        val chats = rawChats as? JSONObject
        if (chats != null) {
            require(chats.length() <= 1000) { "AI түүхийн тоо хэт их байна." }
            val keys = chats.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                require(id.toLongOrNull()?.let { it > 0 && it.toString() == id } == true) { "Хүслийн ID буруу байна." }
                val incoming = chats.getJSONArray(id)
                require(incoming.length() % 2 == 0) { "AI түүх бүрэн биш байна." }
                for (index in 0 until incoming.length()) {
                    val message = incoming.getJSONObject(index)
                    require(message.optString("role") == if (index % 2 == 0) "user" else "assistant") { "AI түүхийн дараалал буруу." }
                    require(message.opt("content") is String && message.getString("content").length <= 12000) { "AI түүхийн бичвэр буруу." }
                }
                val key = "wish_chat_" + id
                val existing = JSONArray(oldChats[key] ?: "[]")
                require(existing.length() % 2 == 0) { "Төхөөрөмжийн AI түүх бүрэн биш байна." }
                // Match entire exchanges in order, even when the local history has diverged.
                // Re-importing the same backup then becomes a no-op without deleting local messages.
                fun sameMessage(localIndex: Int, importedIndex: Int): Boolean {
                    val local = existing.getJSONObject(localIndex)
                    val imported = incoming.getJSONObject(importedIndex)
                    return local.optString("role") == imported.optString("role") &&
                        local.optString("content") == imported.optString("content")
                }
                var matched = 0
                for (localIndex in 0 until existing.length() step 2) {
                    if (matched >= incoming.length()) break
                    if (sameMessage(localIndex, matched) && sameMessage(localIndex + 1, matched + 1)) matched += 2
                }
                for (index in matched until incoming.length()) existing.put(incoming.getJSONObject(index))
                importedChats[key] = existing.toString()
            }
        }

        fun cancelScheduled(items: JSONArray) {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val id = item.optInt("id", -1)
                if (id <= 0) continue
                val pending = PendingIntent.getBroadcast(
                    this, id, Intent(this, AlarmReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pending != null) {
                    alarmManager.cancel(pending)
                    pending.cancel()
                }
            }
        }

        try {
            cancelScheduled(oldAlarmItems)
            val saved = prefs.edit()
                .putString("wishes_json", wishes.toString())
                .putString("alarms_json", alarms.toString())
                .putString("declaration", root.optString("declaration", ""))
                .putStringSet(
                    "read_lessons",
                    (0 until (root.optJSONArray("readLessons")?.length() ?: 0))
                        .mapNotNull { root.optJSONArray("readLessons")?.optString(it) }
                        .toSet()
                )
                .apply { importedChats.forEach { (key, value) -> putString(key, value) } }
                .commit()
            check(saved) { "Мэдээллийг төхөөрөмжид хадгалж чадсангүй." }

            for (i in 0 until newAlarmItems.length()) {
                val o = newAlarmItems.optJSONObject(i) ?: continue
                applyAlarm(
                    WishAlarm(
                        o.optInt("id"), o.optString("wish"), o.optInt("hour"),
                        o.optInt("minute"), o.optBoolean("enabled", true),
                        (0 until (o.optJSONArray("repeatDays")?.length() ?: 0))
                            .mapNotNull { o.optJSONArray("repeatDays")?.optInt(it) },
                        o.optString("gratitude"), o.optBoolean("hourly", false)
                    ),
                    requestPermissionIfNeeded = false
                )
            }
        } catch (failure: Exception) {
            try {
                cancelScheduled(newAlarmItems)
                val rolledBack = prefs.edit()
                    .putString("wishes_json", oldWishes)
                    .putString("alarms_json", oldAlarms)
                    .putString("declaration", oldDeclaration)
                    .putStringSet("read_lessons", oldReadLessons)
                    .apply {
                        importedChats.keys.forEach { key ->
                            val previous = oldChats[key]
                            if (previous == null) remove(key) else putString(key, previous)
                        }
                    }
                    .commit()
                check(rolledBack) { "Өмнөх мэдээллийг буцааж хадгалж чадсангүй." }
                for (i in 0 until oldAlarmItems.length()) {
                    val o = oldAlarmItems.optJSONObject(i) ?: continue
                    applyAlarm(
                        WishAlarm(
                            o.optInt("id"), o.optString("wish"), o.optInt("hour"),
                            o.optInt("minute"), o.optBoolean("enabled", true),
                            (0 until (o.optJSONArray("repeatDays")?.length() ?: 0))
                                .mapNotNull { o.optJSONArray("repeatDays")?.optInt(it) },
                            o.optString("gratitude"), o.optBoolean("hourly", false)
                        )
                    )
                }
            } catch (rollbackFailure: Exception) {
                failure.addSuppressed(rollbackFailure)
            }
            throw IllegalStateException(
                "Сэргээх явцад алдаа гарсан тул өмнөх мэдээллийг буцаахыг оролдлоо: ${failure.message}",
                failure
            )
        }
    }

    data class WishAlarm(val id: Int, val wish: String, val hour: Int, val minute: Int, val enabled: Boolean, val repeatDays: List<Int> = emptyList(), val gratitude: String = "", val hourly: Boolean = false)
    private fun getAlarms(): MutableList<WishAlarm> {
        val arr = JSONArray(prefs.getString("alarms_json", "[]"))
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            WishAlarm(o.optInt("id"), o.optString("wish"), o.optInt("hour"), o.optInt("minute"), o.optBoolean("enabled", true), (0 until (o.optJSONArray("repeatDays")?.length() ?: 0)).mapNotNull { j -> o.optJSONArray("repeatDays")?.optInt(j) }, o.optString("gratitude"), o.optBoolean("hourly", false))
        }.toMutableList()
    }
    private fun saveAlarms(items: List<WishAlarm>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("id",it.id).put("wish",it.wish).put("hour",it.hour).put("minute",it.minute).put("enabled",it.enabled).put("repeatDays",JSONArray(it.repeatDays)).put("gratitude",it.gratitude).put("hourly",it.hourly)) }
        prefs.edit().putString("alarms_json",arr.toString()).apply()
    }

    private fun applyAlarm(a: WishAlarm, requestPermissionIfNeeded: Boolean = true) {
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, AlarmReceiver::class.java).putExtra("wish",a.wish).putExtra("gratitude",a.gratitude).putExtra("alarmId",a.id)
        val pi = PendingIntent.getBroadcast(this,a.id,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (!a.enabled) { am.cancel(pi); pi.cancel(); return }
        val c = AlarmSchedule.next(java.util.Calendar.getInstance(), a.hour, a.minute, a.repeatDays, a.hourly)

        if (android.os.Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            if (!requestPermissionIfNeeded) {
                throw IllegalStateException("Яг цагийн сэрүүлгийн зөвшөөрөл олгогдоогүй байна.")
            }
            prefs.edit().putBoolean("pending_alarm_permission", true).apply()
            Toast.makeText(this,"Яг цагийн сэрүүлгийн зөвшөөрөл нээж байна. Зөвшөөрөөд апп руу буцаж орно уу.",Toast.LENGTH_LONG).show()
            startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,android.net.Uri.parse("package:$packageName")))
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi) else am.setExact(AlarmManager.RTC_WAKEUP,c.timeInMillis,pi)
    }
    private fun showWishPhoto(uriText: String, wishTitle: String) {
        val image = ImageView(this).apply { setImageURI(android.net.Uri.parse(uriText)); scaleType = ImageView.ScaleType.FIT_CENTER; setBackgroundColor(0xFF080A1B.toInt()) }
        val dialog = AlertDialog.Builder(this).setTitle(wishTitle).setView(image).setPositiveButton("Хаах", null).create()
        dialog.show()
        dialog.window?.setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT, android.view.WindowManager.LayoutParams.MATCH_PARENT)
    }

    override fun onResume() {
        super.onResume()
        if (!::list.isInitialized) return
        val pending = prefs.getBoolean("pending_alarm_permission", false)
        if (pending && (android.os.Build.VERSION.SDK_INT < 31 || (getSystemService(ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms())) {
            prefs.edit().putBoolean("pending_alarm_permission", false).apply()
            getAlarms().filter { it.enabled }.forEach { alarm ->
                try { applyAlarm(alarm, false) } catch (e: Exception) { Toast.makeText(this, "Сэрүүлэг тохируулж чадсангүй: ${e.message}", Toast.LENGTH_LONG).show() }
            }
            Toast.makeText(this, "Сэрүүлгийн зөвшөөрөл авлаа. Идэвхтэй сэрүүлгүүдийг дахин тохирууллаа.", Toast.LENGTH_LONG).show()
        }
    }

    private fun openAlarmPermissionSettings(action: String) {
        try {
            val target = Intent(action).apply {
                if (action == android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS &&
                    android.os.Build.VERSION.SDK_INT >= 26) {
                    putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
                } else if (action == android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                    this.action = android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                    data = android.net.Uri.parse("package:$packageName")
                } else data = android.net.Uri.parse("package:$packageName")
            }
            startActivity(target)
        } catch (_: Exception) {
            try {
                startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                Toast.makeText(this, "Утасны Тохиргоо хэсгээс аппын зөвшөөрлийг нээнэ үү.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun scheduleTestAlarm(): Boolean {
        val manager = getSystemService(ALARM_SERVICE) as AlarmManager
        if (android.os.Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) {
            Toast.makeText(this, "Эхлээд яг цагийн сэрүүлгийн зөвшөөрөл өгнө үү.", Toast.LENGTH_LONG).show()
            return false
        }
        if (!androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled() ||
            (android.os.Build.VERSION.SDK_INT >= 26 &&
                (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager)
                    .getNotificationChannel("wish_alarm")?.importance == android.app.NotificationManager.IMPORTANCE_NONE)) {
            Toast.makeText(this, "Эхлээд мэдэгдлийн зөвшөөрөл өгнө үү.", Toast.LENGTH_LONG).show()
            return false
        }
        val wish = load().firstOrNull()
        val intent = Intent(this, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_TEST)
            .putExtra("alarmId", AlarmReceiver.TEST_ALARM_ID)
            .putExtra("wish", wish?.title ?: "Туршилтын сэрүүлэг")
        val pending = PendingIntent.getBroadcast(this, AlarmReceiver.TEST_ALARM_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return try {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 60000L, pending)
            Toast.makeText(this, "Туршилтын сэрүүлгийг 1 минутын дараа тохирууллаа. Утсаа түгжээд шалгана уу.", Toast.LENGTH_LONG).show()
            true
        } catch (_: SecurityException) {
            pending.cancel()
            Toast.makeText(this, "Сэрүүлгийн зөвшөөрлийг дахин шалгана уу.", Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun showAlarmPermissionStatus() {
        val notifications = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        val notificationAllowed = androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()
        val channelAllowed = android.os.Build.VERSION.SDK_INT < 26 ||
            notifications.getNotificationChannel("wish_alarm")?.importance != android.app.NotificationManager.IMPORTANCE_NONE
        val exactAllowed = android.os.Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
        val fullScreenAllowed = android.os.Build.VERSION.SDK_INT < 34 || notifications.canUseFullScreenIntent()
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18,10,18,14) }
        fun addPermission(label: String, enabled: Boolean, settingsAction: String) {
            panel.addView(TextView(this).apply {
                text = label + ": " + if (enabled) "Зөвшөөрсөн" else "Тохируулах шаардлагатай"
                textSize = 15f
                setTextColor(if (enabled) 0xFF78CBA5.toInt() else 0xFFFFCC70.toInt())
                setPadding(0,8,0,8)
            })
            if (!enabled) panel.addView(Button(this).apply {
                text = label + " тохируулах"
                styleGoldButton(this)
                setOnClickListener { openAlarmPermissionSettings(settingsAction) }
            }, LinearLayout.LayoutParams(-1,-2))
        }
        addPermission("Мэдэгдэл", notificationAllowed && channelAllowed, android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        addPermission("Яг цагийн сэрүүлэг", exactAllowed, android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        addPermission("Түгжээтэй дэлгэц", fullScreenAllowed, android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
        panel.addView(TextView(this).apply {
            text = "Энэ нь зөвшөөрлийн төлөвийн шалгалт юм. Утасны батарей хэмнэлт, Бүү саад бол горим болон үйлдвэрлэгчийн тохиргооноос сэрүүлэг хамаарч болно. Бодит ажиллагааг утсан дээр туршина уу."
            textSize = 12f; setTextColor(muted); setPadding(0,12,0,4)
        })
        panel.addView(Button(this).apply {
            text = "1 минутын туршилтын сэрүүлэг"
            styleGoldButton(this)
            setOnClickListener { scheduleTestAlarm() }
        }, LinearLayout.LayoutParams(-1,-2))
        panel.addView(TextView(this).apply {
            text = "Туршилт нь үндсэн сэрүүлгийн хуваарийг өөрчлөхгүй. Нэг удаа ажиллана."
            textSize = 12f; setTextColor(muted)
        })
        AlertDialog.Builder(this).setTitle("Сэрүүлгийн зөвшөөрөл")
            .setView(ScrollView(this).apply { addView(panel) })
            .setNeutralButton("Дахин шалгах") { _, _ -> showAlarmPermissionStatus() }
            .setPositiveButton("Хаах",null).show()
    }

    private fun chooseAlarm() {
        val wishes = load()
        if (wishes.isEmpty()) { editWish(null); return }
        AlertDialog.Builder(this).setTitle("Сэрүүлэгт холбох хүслээ сонго").setItems(wishes.map { it.title }.toTypedArray()) { _,i -> scheduleFor(wishes[i].title,null) }.setNeutralButton("Сэрүүлгүүд") { _,_ -> showAlarms() }.setPositiveButton("Зөвшөөрөл") { _,_ -> showAlarmPermissionStatus() }.show()
    }
    private fun scheduleFor(wish: String, existing: WishAlarm?) {
        AlertDialog.Builder(this).setTitle("Сэрүүлгийн давтамж")
            .setItems(arrayOf("Цаг, өдрөөр тохируулах", "Цаг тутам давтах (24 цаг)")) { _, choice ->
                if (choice == 0) scheduleByTime(wish, existing) else scheduleHourly(wish, existing)
            }.setNegativeButton("Болих", null).show()
    }

    private fun scheduleHourly(wish: String, existing: WishAlarm?) {
        val minutes = android.widget.NumberPicker(this).apply {
            minValue = 0; maxValue = 59
            value = existing?.minute ?: 0
            setFormatter { String.format("%02d", it) }
        }
        AlertDialog.Builder(this).setTitle("Цаг тутмын сэрүүлэг")
            .setMessage("Цаг бүрийн хэдэн минутад дуугарахыг сонгоно уу. Шөнө ч давтана. Хүссэн үедээ түр унтрааж болно.")
            .setView(minutes).setNegativeButton("Болих", null)
            .setPositiveButton("Хадгалах") { _, _ ->
                val alarms = getAlarms()
                val gratitude = load().firstOrNull { it.title == wish }?.gratitude.orEmpty()
                val id = existing?.id ?: generateSequence((System.currentTimeMillis()%Int.MAX_VALUE).toInt().coerceAtLeast(1)) { if (it == Int.MAX_VALUE) 1 else it + 1 }.first { candidate -> alarms.none { it.id == candidate } }
                val item = WishAlarm(id,wish,0,minutes.value,true,emptyList(),gratitude,true)
                if (existing == null) alarms.add(item) else {
                    val ix = alarms.indexOfFirst { it.id == existing.id }
                    if (ix >= 0) alarms[ix] = item
                }
                saveAlarms(alarms)
                applyAlarm(item)
                showAlarms()
            }.show()
    }

    private fun scheduleByTime(wish: String, existing: WishAlarm?) {
        val now = java.util.Calendar.getInstance()
        val picker = TimePicker(this).apply {
            setIs24HourView(true)
            hour = existing?.hour ?: now.get(java.util.Calendar.HOUR_OF_DAY)
            minute = existing?.minute ?: now.get(java.util.Calendar.MINUTE)
        }
        AlertDialog.Builder(this)
            .setTitle("⏰  СЭРҮҮЛГИЙН ЦАГ СОНГОХ")
            .setMessage("Цаг, минутыг сонгоод Үргэлжлүүлэх товчийг дарна уу.")
            .setView(picker)
            .setNegativeButton("Болих", null)
            .setPositiveButton("Үргэлжлүүлэх") { _, _ ->
                val h = picker.hour
                val m = picker.minute
                val dayNames = arrayOf("Ням","Даваа","Мягмар","Лхагва","Пүрэв","Баасан","Бямба")
                val selected = BooleanArray(7) { index -> (index + 1) in (existing?.repeatDays ?: emptyList()) }
                AlertDialog.Builder(this).setTitle("Давтах өдрөө сонго")
                    .setMessage(String.format("Сонгосон цаг: %02d:%02d", h, m) + "\nӨдөр сонгохгүй бол нэг удаа дуугарна.")
                    .setMultiChoiceItems(dayNames,selected) { _, which, checked -> selected[which] = checked }
                    .setNegativeButton("Буцах",null).setPositiveButton("Хадгалах") { _,_ ->
                        val days = selected.indices.filter { index -> selected[index] }.map { index -> index + 1 }
                        val alarms = getAlarms()
                        val gratitude = load().firstOrNull { it.title == wish }?.gratitude.orEmpty()
                        val item = WishAlarm(existing?.id ?: (System.currentTimeMillis()%Int.MAX_VALUE).toInt(),wish,h,m,true,days,gratitude)
                        if(existing==null) alarms.add(item) else {
                            val ix = alarms.indexOfFirst { it.id == existing.id }
                            if(ix>=0) alarms[ix] = item
                        }
                        saveAlarms(alarms)
                        applyAlarm(item)
                        Toast.makeText(this,"Сэрүүлэг хадгалагдлаа: " + String.format("%02d:%02d",h,m),Toast.LENGTH_LONG).show()
                        showAlarms()
                    }.show()
            }.show()
    }
    private fun showAlarmListDialog(builder: AlertDialog.Builder) {
        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.apply {
                isAllCaps = false
                contentDescription = "Сэрүүлгийн зөвшөөрөл нээх"
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isAllCaps = false
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.isAllCaps = false
        }
        dialog.show()
    }

    private fun showAlarms() {
        val alarms=getAlarms()
        if(alarms.isEmpty()) {
            showAlarmListDialog(AlertDialog.Builder(this).setMessage("Одоогоор сэрүүлэг тохируулаагүй байна.")
                .setPositiveButton("Шинэ сэрүүлэг") { _,_ -> chooseAlarm() }
                .setNeutralButton("Зөвшөөрөл") { _,_ -> showAlarmPermissionStatus() }
                .setNegativeButton("Хаах",null))
            return
        }
        val labels=alarms.map { a -> "${if(a.enabled) "●" else "○"}  ${if(a.hourly) "Цаг бүр :${String.format("%02d",a.minute)}" else String.format("%02d:%02d",a.hour,a.minute)}  •  ${a.wish}  •  ${if(a.hourly) "24 цаг давтана" else if(a.repeatDays.isEmpty()) "Нэг удаа" else "Давтана"}" }.toTypedArray()
        showAlarmListDialog(AlertDialog.Builder(this).setTitle("Миний сэрүүлгүүд").setItems(labels) { _,i ->
            val a=alarms[i]
            AlertDialog.Builder(this).setTitle(a.wish).setItems(arrayOf(if(a.enabled) "Түр унтраах" else "Идэвхжүүлэх","Цагийг өөрчлөх","Устгах")) { _,action ->
                when(action) {
                    0 -> { val updated=a.copy(enabled=!a.enabled); saveAlarms(alarms.map{if(it.id==a.id) updated else it}); applyAlarm(updated); showAlarms() }
                    1 -> scheduleFor(a.wish,a)
                    2 -> { val am=getSystemService(ALARM_SERVICE) as AlarmManager; val pi=PendingIntent.getBroadcast(this,a.id,Intent(this,AlarmReceiver::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE); am.cancel(pi); saveAlarms(alarms.filterNot{it.id==a.id}); showAlarms() }
                }
            }.show()
        }.setPositiveButton("＋ Шинэ сэрүүлэг") { _,_ -> chooseAlarm() }.setNeutralButton("Зөвшөөрөл") { _,_ -> showAlarmPermissionStatus() }.setNegativeButton("Хаах",null))
    }

}

private fun Int?.orZero(): Int = this ?: 0

private class SimpleWatcher(val changed: () -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed() }
    override fun afterTextChanged(s: android.text.Editable?) {}
}
