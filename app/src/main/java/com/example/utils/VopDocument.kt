package com.example.utils

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

data class VopSection(
    val id: String,
    val title: String,
    val paragraphs: List<String>
)

object VopDocument {
    const val ASSET_FILE_NAME = "MiniSklady_VOP_2026.pdf"
    const val TITLE = "VŠEOBECNÉ OBCHODNÍ PODMÍNKY"
    const val SUBTITLE = "MiniSklady Ostrava"
    const val WEBSITE = "www.minisklady-ostrava.cz"
    const val EFFECTIVE_DATE = "28.07.2021"
    const val PAGE_COUNT = 9

    val SECTIONS: List<VopSection> = listOf(
        VopSection(
            id = "vop_1",
            title = "1. ÚVODNÍ USTANOVENÍ",
            paragraphs = listOf(
                "1. Tyto všeobecné obchodní podmínky (dále jen „VOP“) jsou dokumentem podnikatele - obchodní společnosti mini SKLADY, s.r.o. IČ 08678669, se sídlem Pavlovova 2701/50, 700 30 Ostrava Zábřeh (dále též jen „pronajímatel“). Tyto VOP jsou přístupné v sídle pronajímatele.",
                "2. VOP upravují vzájemná práva a povinnosti smluvních stran vzniklé v souvislosti s uzavřením smlouvy o nájmu materiálových kontejnerů za účelem skladování movitých věcí (v těchto VOP též jen „Smlouva o pronájmu MiniSklady Ostrava“ či „Smlouva“) uzavírané mezi pronajímatelem specifikovaným v odst. 1 tohoto článku VOP a jinou fyzickou či právnickou osobou coby nájemcem (dále jen „nájemce“).",
                "3. Tyto VOP jsou součástí Smlouvy. Odchylná ujednání ve Smlouvě mají přednost před ustanoveními VOP. Smlouva a VOP jsou vyhotoveny v českém jazyce."
            )
        ),
        VopSection(
            id = "vop_2",
            title = "2. PŘEDMĚT SMLOUVY",
            paragraphs = listOf(
                "1. Předmětem Smlouvy je pronájem materiálových kontejnerů ve vlastnictví pronajímatele za účelem uložení movitých věcí nájemce (dále též jen „předmět nájmu“, „kontejner“ či „materiálový kontejner“). Pronajímatel se smlouvou zavazuje přenechat nájemci předmět nájmu k dočasnému užívání a nájemce se smlouvou zavazuje platit za to pronajímateli sjednané nájemné, případně další platby sjednané smlouvou a těmito VOP.",
                "2. Nájemce se zavazuje užívat předmět nájmu výhradně k uložení movitých věcí v souladu s podmínkami stanovenými ve Smlouvě a v těchto VOP. Nájemce je oprávněn užívat kontejner pouze v místě jeho umístění v areálu pronajímatele, tj. v areálu společnosti Kontejnery Ostrava, s.r.o. v Ostravě – Vítkovicích, na ulici Místecká. Nájemce není oprávněn předmět nájmu kamkoliv přemisťovat.",
                "3. Pronajímatel nabízí pronájem více druhů (velikostí) kontejnerů, a to konkrétně: velikosti – S, M, L a XL.",
                "4. Specifikaci předmětu nájmu, zejména počet a druh (velikost) pronajatých kontejnerů označí smluvní strany vždy konkrétně ve Smlouvě."
            )
        ),
        VopSection(
            id = "vop_3",
            title = "3. VÝŠE A SPLATNOST NÁJEMNÉHO A DOBA NÁJMU",
            paragraphs = listOf(
                "1. Pronajímatel může stanovit obecně výši nájemného v závislosti na druhu (velikosti) pronajatého kontejneru a době pronájmu v Ceníku, jež může zveřejnit na www.minisklady-ostrava.cz.",
                "2. Na základě ceny uvedené v Ceníku mohou smluvní strany jednat o její úpravě a stanovení konkrétní výše nájemného pro konkrétní smluvní vztah. Na základě předmětného předsmluvního jednání pak strany uvedou přesnou výši nájemného vztahující se ke konkrétnímu předmětu nájmu a ke konkrétní době pronájmu, jež je vždy uvedena ve Smlouvě.",
                "3. V případě, že by z jakéhokoliv důvodu přesná cena nájemného výslovně, jasně, určitě a srozumitelně nevyplývala ze smlouvy, pak vždy platí, že je nájemce povinen hradit pronajímateli cenu nájemného za příslušný druh (velikost) pronajatého kontejneru a za příslušné období trvání nájemního vztahu uvedenou v Ceníku pronajímatele – a to ve znění účinném k prvnímu dni trvání nájemního vztahu (v případě prodlužování nájmu vždy k prvnímu dni dalšího období prodloužení nájmu).",
                "4. Není-li mezi stranami ve smlouvě výslovně sjednáno jinak, hradí se nájemné při předání kontejneru vždy v aktuálním měsíci na aktuální měsíc, a to buď v hotovosti k rukám pronajímatele na základě pokladního dokladu, nebo bezhotovostním převodem na základě faktury vystavené současně s uzavřením Smlouvy.",
                "5. V případě prodlužování nájmu je nájemné na další období nájmu splatné vždy k prvnímu dni tohoto dalšího období (měsíc) prodloužení nájmu.",
                "6. Smluvní strany se mohou ve Smlouvě dohodnout, že nájemce je povinen složit pronajímateli před zahájením pronájmu vratnou kauci, a to ve výši stanovené ve Smlouvě. Kauce, bude-li nájemcem složena, bude po celou dobu trvání nájemního vztahu deponována u pronajímatele a nebude úročena. Pronajímatel je oprávněn využít kauci na úhradu jakýchkoliv splatných pohledávek pronajímatele za nájemcem z titulu Smlouvy či těchto VOP, případně na náhradu škody, která vznikla pronajímateli porušením povinností nájemce. V případě čerpání kauce je nájemce povinen do 10-ti pracovních dnů ode dne, kdy mu pronajímatel oznámil výši čerpání, kauci doplnit do původní výše. Pronajímatel je oprávněn výši čerpání oznámit elektronicky na e-mailovou adresu nájemce uvedenou v záhlaví Smlouvy. V případě ukončení nájmu je pronajímatel kauci (resp. zbývající nevyčerpanou část kauce) vrátit nájemci nejpozději do 15-ti dnů od ukončení trvání nájemního vztahu dle Smlouvy, vždy však zásadně až po uhrazení veškerých pohledávek pronajímatele za nájemcem dle Smlouvy."
            )
        ),
        VopSection(
            id = "vop_pojisteni",
            title = "POJIŠTĚNÍ PŘEDMĚTU NÁJMU, POJIŠTĚNÍ VĚCÍ ULOŽENÝCH V PŘEDMĚTU NÁJMU",
            paragraphs = listOf(
                "1. Pronajímatel prohlašuje, že je pojištěn proti škodám, jež mohou vzniknout na pronajatém kontejneru.",
                "2. Pronajímatel prohlašuje, že má sjednáno pojištění na věci uložené v pronajatých kontejnerech – a to standardně do výše 1 mil. Kč.",
                "3. Pojištění dle předchozího odstavce se vztahuje rovněž na odcizení věcí – avšak výlučně v případě násilného vniknutí pachatele do pronajatého kontejneru – podmínkou však zásadně bude prokázání skutečnosti, že pachatel násilně překonal překážku v podobě řádného zabezpečení (uzamčení) pronajatého kontejneru (když nájemce je povinen sám a na své náklady uzamčení pronajatého kontejneru zajistit). Současně je podmínkou pojištění vždy prokázání, jaké věci nájemce a v jaké hodnotě byly v pronajatém kontejneru nájemcem uloženy.",
                "4. Dle smluvních pojistných podmínek je pronajímatel dále pojištěn za újmu takto: Pojištění ve výši 5 mil. korun českých za odpovědnost za újmu z činnosti pronajímatele – tj. pokud svým konáním (přepravou, manipulací, montáží, atd.) způsobí pronajímatel škodu třetí osobě (nájemci, vlastníkovi uložených věcí), bude pojišťovna likvidovat tuto pojistnou událost do výše uvedené částky."
            )
        ),
        VopSection(
            id = "vop_4",
            title = "4. PŘÍSTUP K PŘEDMĚTU NÁJMU, ZABEZPEČENÍ",
            paragraphs = listOf(
                "1. Předmět nájmu je umístěn v areálu pronajímatele, a to v samostatném ohraničeném prostoru určeném výlučně pro umístění materiálových kontejnerů pronajatých za účelem uložení věcí nájemců (dále též jen „areál MiniSklady“).",
                "2. Přístup do areálu MiniSklady je nájemcům umožněn neomezeně, 24 hodin denně – za dodržení pravidel pro užívání bezpečnostního systému. Pravidla pro užívání bezpečnostního systému jsou uvedena níže v těchto VOP, dále pak může pronajímatel pravidla pro užívání bezpečnostního systému uvést na svých internetových stránkách www.minisklady-ostrava.cz nebo písemnou formou, v níž budou předána nájemcům při podpisu Smlouvy či kdykoliv následně v průběhu trvání nájemního vztahu.",
                "3. Nájemce bere na vědomí, že areál MiniSklady je zabezpečen následovně: areál je opatřen zabezpečovacím zařízením s hlásičem pohybu v případě, kdy nedojde k řádnému odkódování tohoto bezpečnostního zařízení.",
                "4. Při uzavření Smlouvy nájemce obdrží od Pronajímatele universální přístupový čip, a to v počtu kusů dle zájmu nájemce (počet kusů předaných universálních čipů je uveden ve Smlouvě). Smluvní strany sjednávají, že cena universálního přístupového čipu je stanovena na 200,- Kč za kus. Nájemce je povinen uhradit pronajímateli zálohu na cenu čipu ve výši 200,- Kč, a to za každý čip předaný při podpisu Smlouvy či následně kdykoliv v průběhu jejího trvání. V případě ukončení smlouvy je nájemce povinen odevzdat převzaté čipy zpět pronajímateli a pronajímatel je povinen vrátit nájemci uhrazenou zálohu 200,- Kč za každý vrácený nepoškozený funkční čip. Za čipy, které nebudou pronajímateli řádně vráceny, či budou zničeny nebo nefunkční, není pronajímatel povinen vracet zálohu nájemci a záloha propadá pronajímateli coby cena předmětných čipů. Pokud si nájemce čip ponechá a neodevzdá jej pronajímateli, nebude mu záloha v souladu s předchozí větou vrácena a současně nájemce bere na vědomí, že k okamžiku ukončení nájemního vztahu bude předmětný čip ze strany pronajímatele zablokován a nebude již s ním možný vstup do areálu MiniSklady.",
                "5. Nájemce je povinen opatrovat přístupový čip tak, aby nedošlo k jeho předání třetím osobám, jeho ztrátě, odcizení či poškození. V případě ztráty, odcizení či poškození bezpečnostního čipu je nájemce povinen toto okamžitě ohlásit pronajímateli s tím, že dosavadní čip bude zablokován a nájemce obdrží nový bezpečnostní čip. V případě, kdy nájemce nesplní svoji povinnost počínat si tak, aby nedošlo k předání třetím osobám, ztrátě, odcizení či poškození, nese veškeré důsledky s tím spojené včetně povinnosti k náhradě škody v plné výši, přičemž nájemce je tímto informován a je si vědom skutečnosti, že takovým jednáním či opomenutím může být způsobena škoda nejen pronajímateli, ale též ostatním nájemcům, a to na věcech uložených v areálu MiniSklady.",
                "5b. Nájemce bere na vědomí, že z důvodu bezpečnosti a ochrany majetku pronajímatele a nájemců, je zabezpečovací zařízení vybaveno pamětí s možností zpětné kontroly vstupů do areálu Minisklady – tj. kontroly zadaných přístupových čipů včetně času jejich zadání. Dále pak nájemce bere na vědomí, že areál MiniSklady je z důvodu bezpečnosti a ochrany majetku a též ochrany osob vstupujících do areálu MiniSklady vybaven kamerovým systémem, jež umožňuje sledování předmětného areálu včetně osob v něm se pohybujících (konkrétně celý prostor areálu MiniSklady, vstup do areálu – vstupní brána a únikový východ, okolí pronajatých kontejnerů) a současně tento systém uchovává záznam pro možnost zpětného shlédnutí. Předmětem sledování kamer zásadně není vnitřní prostor pronajatých kontejnerů. Souhlas s umístěním kamerového systému v areálu MiniSklady a pořizováním obrazového či obrazově-zvukového záznamu je povinen nájemce udělit pronajímateli při uzavření Smlouvy, přičemž udělení tohoto souhlasu je nezbytnou podmínkou uzavření a trvání Smlouvy.",
                "6. Přístup do areálu MiniSklady je nájemcům umožněn za podmínky přiložení bezpečnostního čipu při vstupu/odchodu do/z areálu. Po opuštění areálu dojde k automatickému zakódování areálu. V případě dalšího pohybu v areálu či dalšího vstupu do areálu je nutno v takovém případě vždy opětovně přiložit bezpečnostní čip nájemce."
            )
        ),
        VopSection(
            id = "vop_5",
            title = "5. PRÁVA A POVINNOSTI SMLUVNÍCH STRAN",
            paragraphs = listOf(
                "1. Nájemce je povinen zkontrolovat předmět nájmu a jeho stav před zahájením nájemního vztahu a nejpozději v okamžiku předání předmětu nájmu k užívání oznámit pronajímateli případné vady předmětu nájmu. Pronajímatel odpovídá za to, že je předmět nájmu obecně způsobilý k uložení movitých věcí nájemce. Nájemce odpovídá za to, že do předmětu nájmu bude ukládat pouze věci vhodné k takovému způsobu uložení – tj. k uložení v průmyslovém kontejneru.",
                "2. Uzavřením Smlouvy nájemce potvrzuje, že předmět nájmu převzal, a to ve stavu způsobilém ke sjednanému účelu užívání.",
                "3. Nájemce je povinen zajistit si před zahájením nájmu na vlastní náklady vhodný zámek a klíče za účelem uzavření pronajatého kontejneru. Smluvní strany sjednávají, že klíče k pronajatému kontejneru po dobu trvání nájmu bude mít k dispozici výhradně nájemce. Nájemce bere na vědomí, že za uzamčení a zabezpečení přístupu do pronajatého kontejneru odpovídá výlučně sám nájemce.",
                "4. Nájemce není oprávněn rozhodovat o konkrétním místě uložení předmětu nájmu, stejně tak není nájemce oprávněn předmět nájmu jakkoliv přemisťovat, požadovat jeho přemístění, či jej odvézt z areálu pronajímatele.",
                "5. Nájemce je oprávněn využívat předmět nájmu za účelem uložení movitých věcí, vhodných k uložení tímto způsobem. Nájemce souhlasí s tím, že při uložení/vykládce věcí uložených v předmětu nájmu je vždy oprávněn být přítomen zástupce pronajímatele.",
                "6. Nájemce je povinen užívat předmět nájmu tak, aby nedošlo k jeho poškození jak zevnitř, tak vně, aby nebyly poškozeny či odstraněny identifikační štítky pronajatého kontejneru ani snížena jejich čitelnost.",
                "7. Nájemce není oprávněn umožnit užívání kontejneru třetí osobě ani přenechat pronajatý kontejner do podnájmu bez předchozího písemného souhlasu pronajímatele.",
                "8. Nájemce není oprávněn ukládat do předmětu nájmu zejména následující věci:\n• věci k dlouhodobému uložení do kontejneru nevhodné (např. rychle se kazící věci, věci v důsledku jejichž uložení by hrozilo poškození či znečištění předmětu nájmu, věci jež by mohly být v důsledku uložení touto formou poničeny – např. z důvodu srážení vlhkosti, vysoké teploty či mrazu apod.)\n• věci, jejichž držení ze strany nájemce je v rozporu se zákonem\n• veškeré odpady (zvláště pak stavební odpad a nebezpečné odpady)\n• chemické látky, návykové a psychotropní látky, hořlaviny, pyrotechniku apod.",
                "9. Nájemce bere na vědomí a souhlasí s tím, že zástupce pronajímatele je oprávněn neumožnit nájemci uložit do pronajatého kontejneru věci uvedené v předchozím odstavci, a dále věci dle názoru pronajímatele zřejmě nevhodné.",
                "10. Nájemce je povinen při uložení věcí do kontejneru tyto zabezpečit proti poškození, tj. zejména je zabezpečit proti jejich posunu/pohybu v kontejneru (zejména s ohledem na skutečnost, že s kontejnerem může být případně v průběhu trvání nájmu pronajímatelem manipulováno v rámci areálu MiniSklady), dále je pak zabezpečit proti poškození (zejména rozbití, oděru, vlhkosti atd. – například jejich zabalením, přikrytím apod.).",
                "10b. V případě zničení či poškození kontejneru z důvodů vylučujících odpovědnost nájemce a bránícího řádnému užívání kontejneru (např. živelnou pohromou, vykradením, vandalismem, nehodou při manipulaci ze strany pronajímatele apod.) je pronajímatel povinen zabezpečit nájemci k užívání jiný kontejner ve srovnatelné kvalitě s původním předmětem nájmu.",
                "11. Nájemce souhlasí s tím, že kromě jiných případů výslovně uvedených v této smlouvě, je pronajímatel oprávněn vniknout vlastními silami do pronajatého kontejneru v průběhu trvání nájmu v případě, kdy to bude vyžadovat výjimečná situace (např. prevence vzniku škody, nebezpečí ohrožení na zdraví, na životě či škody na majetku, požár, živelná pohroma apod.). O nutnosti takového zásahu bude pronajímatel nájemce bezprostředně informovat a po pominutí takové výjimečné situace zajistí další nerušené pokračování nájemního vztahu.",
                "12. Nájemce i pronajímatel se zavazují si vzájemně nejpozději do pěti pracovních dní oznámit jakékoliv změny týkající se kontaktních údajů, tj. zejména změna adresy nájemce, změna sídla pronajímatele, změna kontaktních e-mailových adres uvedených v záhlaví této smlouvy. Změna může být oznámena i elektronicky formou neskenovaného dokumentu obsahujícího podpis oznamovatele na e-mailovou adresu druhé smluvní strany uvedenou v záhlaví této smlouvy (s potvrzením přijetí takové změny druhou smluvní stranou), nebo písemně."
            )
        ),
        VopSection(
            id = "vop_6",
            title = "6. UKONČENÍ NÁJMU",
            paragraphs = listOf(
                "1. Nájemní vztah může být ukončen výlučně v následujících případech a výlučně následujícím způsobem (jiný způsob ukončení nájemního vztahu před sjednanou dobou trvání nájmu se výslovně vylučuje):\n" +
                    "a) dohodou obou smluvních stran, a to buď písemnou dohodou, nebo formou nascanovaného dokumentu obsahujícího přesné datum ukončení nájemního vztahu, a potvrzeného stejnou formou druhou smluvní stranou, a to prostřednictvím e-mailové komunikace (na e-mailové adresy uvedené v záhlaví této smlouvy).\n" +
                    "b) uplynutím doby určité, na kterou byl nájem sjednán. V případě, kdy nájemce i po ukončení trvání nájemního vztahu bude dále řádně užívat předmět nájmu a současně řádně a včas hradit nájemné a veškeré další splatné pohledávky pronajímatele dle této smlouvy, přičemž současně pronajímatel neoznámí nájemci do 10-ti dnů ode dne, kdy měl nájemní vztah skončit, že trvá na tom, aby mu nájemce předmět nájmu odevzdal (oznámení postačí elektronickou formou na email nájemce uvedený v záhlaví Smlouvy), platí, že nájemní smlouva byla znovu uzavřena za podmínek ujednaných původně (přičemž byla-li původně sjednána nájemní doba delší než půl roku, platí že nyní byla uzavřena na půl roku, byla-li původně sjednána doba kratší, pak platí, že byla uzavřena na tuto kratší dobu). Toto automatické prodlužování nájmu bude uplatněno i opakovaně.\n" +
                    "c) Do 10-ti dnů ode dne doručení výpovědi pronajímatele z důvodu, že se nájemce dostal do prodlení s úhradou nájemného či jakékoliv jiné pohledávky pronajímatele dle této smlouvy (např. smluvní pokuty, doplnění kauce apod.). To neplatí v případě, že do takto stanoveného dne ukončení nájmu nájemce veškeré své splatné dluhy zcela vyrovná – v takovém případě k ukončení nájemního vztahu v důsledku výpovědi nedojde a běží nájemní vztah dále za podmínek sjednaných Smlouvou. Výpověď dle tohoto ustanovení je pronajímatel oprávněn zaslat nájemci formou nascanovaného dokumentu obsahujícího podpis Pronajímatele, a to elektronicky na e-mail nájemce uvedený v záhlaví této smlouvy.\n" +
                    "d) Do deseti dnů ode dne doručení výpovědi pronajímatele v případě, že nájemce poruší některou z povinností stanovených touto Smlouvou či VOP, přičemž nájemce nesjednal nápravu ani v dodatečné lhůtě poskytnuté mu před doručením výpovědi za tímto účelem pronajímatelem. Výzvu ke sjednání nápravy v dodatečné lhůtě je pronajímatel oprávněn zaslat nájemci elektronicky formou e-mailové zprávy na e-mail nájemce uvedený v záhlaví této smlouvy. Výpověď dle tohoto ustanovení smlouvy je pronajímatel oprávněn zaslat nájemci formou nascanovaného dokumentu obsahujícího podpis Pronajímatele, a to elektronicky na email nájemce uvedený v záhlaví této smlouvy.\n" +
                    "e) Do deseti dnů ode dne doručení výpovědi nájemce v případě, že pronajímatel neumožní v rozporu s touto smlouvou nájemci přístup k pronajatému kontejneru, nebo pokud pronajatý kontejner není nadále způsobilý k účelu sjednanému touto smlouvou, přičemž pronajímatel nesjednal nápravu ani v dodatečné lhůtě poskytnuté mu před doručením výpovědi za tímto účelem nájemcem. Výzvu ke sjednání nápravy v dodatečné lhůtě je nájemce oprávněn zaslat pronajímateli elektronicky formou e-mailové zprávy na e-mail pronajímatele uvedený v záhlaví této smlouvy. Výpověď dle tohoto ustanovení smlouvy je nájemce oprávněn zaslat pronajímateli formou nascanovaného dokumentu obsahujícího podpis nájemce, a to elektronicky na e-mail pronajímatele uvedený v záhlaví této smlouvy.\n" +
                    "f) Okamžitě automaticky ke dni, kdy nájemce doručí pronajímateli odvolání souhlasu se zpracováním osobních údajů a/nebo souhlasu s umístěním kamerového systému a s pořizováním a používáním obrazového a zvukově-obrazového záznamu v areálu MiniSklady ze strany pronajímatele.",
                "3. V případě ukončení trvání nájemního vztahu se nájemce zavazuje písemně protokolárně předat pronajímateli vyklizený a uklizený kontejner, a to nejpozději v poslední den trvání nájmu. Vyklizeným kontejnerem se rozumí prázdný kontejner prostý jakýchkoliv věcí, nacházející se ve stavu, v jakém byl nájemci předán na počátku nájmu s přihlédnutím k běžnému opotřebení. Uklizeným kontejnerem se rozumí kontejner zbavený jakýchkoliv odpadků, obalových materiálů, prachu a nečistot - řádně zametený. Termín předání kontejneru je nájemce povinen si předem, nejpozději jeden týden před termínem ukončení dohodnout s pronajímatelem, přičemž postačí dohoda formou elektronické komunikace (na e-maily nájemce a pronajímatele uvedené v záhlaví této smlouvy).",
                "4. Smluvní strany výslovně sjednávají, že v případě, pokud nebude nájemcem pronajímateli nejpozději k poslednímu dni trvání nájmu protokolárně předán pronajatý kontejner, je pronajímatel oprávněn počínaje dnem následujícím po posledním dni trvání nájmu kontejner vlastními silami otevřít za účelem provedení jeho vyklizení a uklizení pronajímatelem a za účelem uložení věcí z pronajatého kontejneru vhodným způsobem. Nájemce podpisem Smlouvy výslovně souhlasí s tím, že takovéto otevření kontejneru představuje řádný výkon práva pronajímatele a nebude považováno za protiprávní jednání, ani jednání násilné či v rozporu s dobrými mravy, když představuje následek porušení povinnosti nájemce a současně oprávněný postup pronajímatele za účelem možnosti řádného výkonu svých práv a povinností dle této smlouvy.",
                "5. V případě, že nejpozději k poslednímu dni trvání nájmu nedošlo ze strany nájemce k řádnému vyklizení a protokolárnímu předání kontejneru pronajímateli, uloží pronajímatel věci z pronajatého kontejneru vhodným způsobem, a to až do doby, než si je nájemce od pronajímatele vyzvedne, resp. do doby, než s těmito věcmi pronajímatel naloží jiným způsobem v souladu s touto smlouvou. Nájemce je v takovém případě povinen si u pronajímatele bez zbytečného odkladu po ukončení trvání nájmu veškeré tyto věci vyzvednout (termín vyzvednutí si musí předem sjednat s pronajímatelem způsobem stanoveným touto smlouvou pro sjednání přístupu ke kontejneru).",
                "6. Za celou dobu uložení věcí z kontejneru u pronajímatele (jak je uvedeno v předchozích odstavcích tohoto článku VOP) počínaje následujícím dnem po dni ukončení nájmu je nájemce (bývalý nájemce) povinen pronajímateli (bývalému pronajímateli) platit „odměnu za uložení věcí“. Smluvní strany sjednávají, že odměna za uložení věcí bude činit shodnou částku, jaká byla sjednána Smlouvou coby nájemné, a to ve výši přepočtené na jeden den trvání nájmu tak, aby mohla být odměna za uložení věcí vypočtena za přesný počet dnů, po které pronajímatel uložil věci nájemce dle tohoto ustanovení VOP (např. ve smlouvě bylo sjednáno nájemné ve výši 990,- Kč vč. DPH za období od 1.9. do 10.9., což odpovídá v přepočtu na jeden den trvání nájmu částce 99,- Kč za jeden den trvání nájmu – a tato částka tedy bude účtována pronajímatelem coby odměna za uložení věcí za každý den uložení věcí nájemce dle tohoto ustanovení VOP). Na povinnost uhradit odměnu za uložení věcí nemá vliv skutečnost, kolik věcí je u pronajímatele uloženo, tj. nájemce je povinen tuto odměnu hradit v plné výši, dokud si nájemce nevyzvedne (či pronajímatel jiným způsobem dle této smlouvy neukončí uložení) poslední věci z kontejneru původně pronajatého nájemci touto smlouvou. Splatnost odměny za uložení věcí je stanovena automaticky vždy k prvnímu dni následujícího kalendářního týdne zpětně za uplynulý kalendářní týden – nedohodne-li se nájemce s pronajímatelem jinak."
            )
        ),
        VopSection(
            id = "vop_7",
            title = "7. SANKCE ZA PORUŠENÍ SMLUVNÍCH POVINNOSTÍ, ZAJIŠTĚNÍ A UTRVZENÍ DLUHU",
            paragraphs = listOf(
                "1. V případě prodlení nájemce s úhradou nájemného, nebo s doplněním kauce ve lhůtě a způsobem dle Smlouvy a VOP, nebo prodlení s úhradou jakékoliv jiné splatné pohledávky pronajímatele dle Smlouvy a VOP, je nájemce povinen uhradit pronajímateli smluvní pokutu ve výši 0,3% z dlužné částky za každý i započatý den prodlení. Smluvní pokuta je splatná automaticky do tří dnů ode dne prodlení nájemce s příslušnou úhradou.",
                "2. Nájemce bere na vědomí a výslovně souhlasí s tím, že v případě, že se nájemce dostane do prodlení s úhradou jakékoliv splatné pohledávky pronajímatele dle této smlouvy, je pronajímatel oprávněn nevpustit nájemce do areálu MiniSklady a tedy neumožnit nájemci přístup k předmětu pronájmu a provedení nakládky/vykládky věcí z pronajatého kontejneru, dokud nájemce řádně neuhradí pronajímateli veškeré splatné dluhy dle této smlouvy. To neplatí o umožnění nájemci provést vyklizení, úklid a předání kontejneru k poslednímu dni trvání nájemního vztahu, kdy je však pronajímatel v případě, že má nájemce ke dni předání kontejneru splatný dluh vůči pronajímateli, oprávněn uplatnit zadržovací právo k věcem uloženým v kontejneru, jak je stanoveno ve Smlouvě a těchto VOP.",
                "3. V případě, že nájemce nepředá řádně vyklizený kontejner pronajímateli nejpozději v poslední den trvání nájemního vztahu dle Smlouvy, zavazuje se zaplatit pronajímateli jednorázovou smluvní pokutu za takové porušení své smluvní povinnosti, a to ve výši 6.000,- Kč. Tato smluvní pokuta je splatná automaticky do tří dnů od posledního dne trvání nájemního vztahu dle Smlouvy.",
                "4. V případě, že nájemce nepředá řádně uklizený kontejner pronajímateli nejpozději v poslední den trvání nájemního vztahu dle Smlouvy, zavazuje se zaplatit pronajímateli jednorázovou smluvní pokutu za takové porušení své smluvní povinnosti, a to ve výši 200,- Kč. Tato smluvní pokuta je splatná automaticky do tří dnů od posledního dne trvání nájemního vztahu dle této smlouvy.",
                "5. Smluvní strany sjednávají, že případný nárok oprávněné smluvní strany na smluvní pokutu dle těchto VOP či Smlouvy nemá vliv na možnost oprávněné smluvní strany požadovat náhradu škody ve výši převyšující částku smluvní pokuty.",
                "6. V souladu se Smlouvou a těmito VOP má pronajímatel zadržovací právo k věcem uloženým v pronajatém kontejneru, přičemž bližší podmínky uplatnění a výkonu zadržovacího práva, včetně způsobu uspokojení dluhu a zpeněžení zadržených věcí jsou sjednány ve Smlouvě.",
                "7. O zadržení věcí a započetí výkonu zadržovacího práva je pronajímatel povinen vyrozumět dlužníka - nájemce. Takové vyrozumění bude ze strany pronajímatele zasláno nájemci písemně. Smluvní strany výslovně sjednávají, že v případě, že nájemci nedojde zásilka obsahující předmětné vyrozumění, ačkoliv byla pronajímatelem zaslána prostřednictvím provozovatele poštovních služeb na adresu nájemce uvedenou v záhlaví Smlouvy (resp. na poslední adresu oznámenou nájemcem pronajímateli v souladu se Smlouvou a VOP), má se za to, že zásilka byla doručena nájemci pátý pracovní den po jejím odeslání na příslušnou adresu, a to bez ohledu na to, zda si nájemce zásilku u provozovatele poštovních služeb vyzvedl či nikoliv, resp. zda se nájemce na poslední jím oznámené adrese zdržuje či nikoliv, či že nedošla z jakéhokoliv jiného důvodu. Z důvodu zachování dobrých mravů kromě zaslání takové zásilky prostřednictvím poskytovatele poštovních služeb (jež je rozhodná pro stanovení okamžiku jejího doručení nájemci v souladu s předchozí větou) bude neskenovaný dokument obsahující vyrozumění o započetí výkonu zástavního práva současně zaslán pronajímatelem nájemci též elektronicky na poslední oznámenou e-mailovou adresu nájemce a dále bude uložen k nahlédnutí pro nájemce na webových stránkách pronajímatele – na adrese: www.kontejnery-ostrava.cz/dlužníci.php v odkazu „nájemci/dlužníci“, kdy nájemce je oprávněn k přístupu a nahlédnutí do uvedené sekce pod uvedením loginu (jméno a příjmení, resp. obchodní firma nájemce) a hesla (rodné číslo, resp. IČO nájemce)."
            )
        ),
        VopSection(
            id = "vop_8",
            title = "8. ZÁVĚREČNÁ USTANOVENÍ",
            paragraphs = listOf(
                "1. Jakékoliv změny Smlouvy mohou být činěny vždy výhradně písemně, nebo formou nascanovaného dokumentu obsahujícího návrh změny a podpis navrhovatele změny, a to prostřednictvím e-mailové komunikace na e-mailové adresy smluvních stran uvedené v záhlaví této smlouvy, přičemž změna je účinná ke dni přijetí návrhu takové změny druhou smluvní stranou – stejnou formou, jakou byl předložen návrh. Právní jednání dle Smlouvy a VOP, jež neznamenají změnu smlouvy, mohou být činěna formou prostého e-mailu, a to na e-mailové adresy smluvních stran uvedené v záhlaví Smlouvy.",
                "2. Jakékoliv právní jednání pronajímatele dle Smlouvy může být učiněno písemně, a to zásilkou zaslanou prostřednictvím provozovatele poštovních služeb na adresu nájemce uvedenou v záhlaví Smlouvy (resp. na poslední adresu oznámenou nájemcem v souladu se Smlouvou a těmito VOP). Smluvní strany výslovně sjednávají, že se má za to, že zásilka byla doručena nájemci pátý pracovní den po jejím odeslání na příslušnou adresu, a to bez ohledu na to, zda si nájemce zásilku u provozovatele poštovních služeb vyzvedl či nikoliv, resp. zda se nájemce na poslední jím oznámené adrese zdržuje či nikoliv, či že nedošla z jakéhokoliv jiného důvodu. Z důvodu zachování dobrých mravů smluvní strany sjednávají, že kromě zaslání takové zásilky prostřednictvím poskytovatele poštovních služeb (jež je rozhodná pro stanovení okamžiku jejího doručení nájemci v souladu s předchozí větou) bude neskenovaná zásilka současně zaslána pronajímatelem nájemci též elektronicky na poslední oznámenou e-mailovou adresu nájemce a dále bude uložena k nahlédnutí pro nájemce na webových stránkách pronajímatele – na adrese: www.kontejnery-ostrava.cz/dlužníci.php, v odkazu „nájemci/dlužníci“, kdy nájemce je oprávněn k přístupu a nahlédnutí do uvedené sekce pod uvedením loginu (jméno a příjmení, resp. obchodní firma nájemce) a hesla (rodné číslo, resp. IČO nájemce).",
                "3. Tyto VOP jsou účinné od 28.07.2021 (Digitálně podepsal Ing. Přemysl Slíva, Datum: 2021.07.28 14:14:45 +02'00')."
            )
        )
    )

    fun exportAssetVopPdfToCache(context: Context): File {
        val outFile = File(context.cacheDir, ASSET_FILE_NAME)
        context.assets.open(ASSET_FILE_NAME).use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        }
        return outFile
    }

    fun openStandaloneVopPdf(context: Context) {
        try {
            val file = exportAssetVopPdfToCache(context)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (viewIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(Intent.createChooser(viewIntent, "Otevřít VOP (9 stran PDF)"))
            } else {
                shareStandaloneVopPdf(context)
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Nepodařilo se otevřít VOP PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    fun shareStandaloneVopPdf(context: Context) {
        try {
            val file = exportAssetVopPdfToCache(context)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Všeobecné obchodní podmínky MiniSklady Ostrava")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Odeslat / sdílet VOP (9 stran PDF)"))
        } catch (e: Exception) {
            Toast.makeText(context, "Nepodařilo se sdílet VOP PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
