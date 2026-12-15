package pt.aforro.certificados

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

/**
 * Drives the AforroNet site in a WebView: logs in, opens [target], and (when [parse]) reads the balance table.
 * [done] gets rows on success, or an error message; portal mode (parse=false) calls done(null, null) once logged in.
 */
@SuppressLint("SetJavaScriptEnabled")
class Scraper(
    private val web: WebView,
    private val creds: Store.Creds,
    private val target: String,
    private val parse: Boolean,
    private val diagnose: Boolean = false, // on a failed read, copy a masked page outline (user-started imports only)
    private val done: (rows: List<Map<String, String>>?, info: Map<String, String>, err: String?) -> Unit,
) {
    companion object {
        const val BASE = "https://aforronet.igcp.pt/Iimf.AforroNet.UI/services"
        const val LOGIN = "$BASE/login/Login.aspx"
        const val LOGOUT = "$BASE/Login/Sair.aspx"
        const val SALDO = "$BASE/Consulta/Saldo.aspx"
        const val PORTAL = "$BASE/Login/Menu.aspx"
        const val MESSAGES = "$BASE/Messaging/CaixaMsg.aspx"
        private const val NO_TABLE = "Erro ao obter os dados! Não foi possível ler a tabela de certificados."
        const val AUTH_FAILED = "A autenticação no serviço falhou. Verifique utilizador, password e NIF."

        // AforroNet's Saldo page lists each subscription under "DETALHE DOS SALDOS POR PRODUTO": one header table
        // ("Data Subscr. | Subscrição nº | Valor Unitário | Unidades | Valor") then a table per product whose title row
        // reads "CAF Série E". Rows matching the header width and starting with a date are subscriptions.
        // Fallback: the leaf table that looks most like a balance table. Account info comes from #DIVInfoDadosConta.
        // The detail table is paged (10 subscriptions a page): ASP.NET pager links "1 2 ..." (__doPostBack 'Page$N'),
        // or the "lnkNext" image button. Later pages are fetched by posting the form synchronously, so one
        // evaluateJavascript call sees every page and the live page stays on page 1. Callers drop repeated rows.
        private const val PAGES_JS = """function __pages(){var ds=[document],got={};
            function post(d,set){var f=d.forms[0];if(!f)return;var fd=new FormData(f);set(fd);
              var x=new XMLHttpRequest();x.open('POST',new URL(f.getAttribute('action')||'',location.href),false);
              x.setRequestHeader('Content-Type','application/x-www-form-urlencoded');x.send(new URLSearchParams(fd).toString());
              if(x.status==200&&ds.length<20)ds.push(new DOMParser().parseFromString(x.responseText,'text/html'));}
            var nx=document.getElementById('lnkNext');
            if(nx&&nx.form&&!nx.disabled&&nx.offsetParent)post(document,function(fd){
              if(nx.type=='image'){fd.append(nx.name+'.x','1');fd.append(nx.name+'.y','1');}else fd.append(nx.name,nx.value);});
            for(var i=0;i<ds.length;i++){var d=ds[i];[].forEach.call(d.querySelectorAll('a[href*="__doPostBack"]'),function(a){
              var t=a.textContent.trim(),m=(a.getAttribute('href')||'').match(/__doPostBack\('([^']*)','([^']*)'\)/);
              if(!m||!/^\d+$/.test(t)||got[t])return;got[t]=1;
              post(d,function(fd){fd.set('__EVENTTARGET',m[1]);fd.set('__EVENTARGUMENT',m[2]);});});}
            return ds;}"""
        private const val PARSE_JS = """(function(){$PAGES_JS function cells(r){return [].map.call(r.cells,function(c){return c.innerText.trim();});}
            var info={},head=null,rows=[],serie='';
            var names={NomeCliente:'Titular',NumConta:'Conta Aforro'};
            document.querySelectorAll('#DIVInfoDadosConta span[id]').forEach(function(e){var x=e.innerText.trim();if(!x)return;
              var k=e.id.replace(/^.*lbl/i,'');info[names[k]||k.replace(/([a-z])([A-Z])/g,'$1 $2')]=x;});
            var seen={};__pages().forEach(function(doc){var det=doc.getElementById('PanelDetalhe');
            if(det)det.querySelectorAll('table').forEach(function(t){[].forEach.call(t.rows,function(r){var c=cells(r);
              if(!head&&/^data subscr/i.test(c[0]||'')){head=c;return;}
              var m=c.length==1&&c[0].match(/s[ée]rie\s+([A-Z]+)\b/i);if(m){serie=m[1].toUpperCase();return;}
              if(head&&c.length==head.length&&/^\d{1,4}[-\/.]\d{1,2}[-\/.]\d{1,4}/.test(c[0])&&!seen[c.join('|')]){seen[c.join('|')]=1;rows.push([serie].concat(c));}});});});
            if(head&&rows.length)return {table:[['Série'].concat(head)].concat(rows),info:info};
            var best=null,bs=0;
            document.querySelectorAll('table').forEach(function(t){ if(t.querySelector('table'))return;
              var rs=[].map.call(t.rows,cells).filter(function(r){return r.some(function(x){return x;});});
              if(rs.length<2||rs[0].length<3||/movim/i.test(rs[0].join(' ')))return;
              var s=rs.length*rs[0].length*(/s[ée]rie/i.test(t.innerText)?10:1);
              if(s>bs){bs=s;best=rs;}});
            return {table:best,info:info};})()"""

        // Daily extract (Saldo.aspx), in page order: an ALL-CAPS heading (in or out of a table) starts a section; leaf rows fill it.
        // Later pages (see PAGES_JS) add their new rows to the section of the same title.
        const val DAILY_JS = """(function(){$PAGES_JS var all=[];__pages().forEach(function(doc){
            var root=doc.getElementById('center-middle')||doc.body,out=[],cur=null;
            function txt(e){return (e.innerText||'').replace(/\s+/g,' ').trim();}
            function caps(t){return t.length>8&&t==t.toUpperCase()&&/[A-Z]/.test(t);}
            function sec(t){cur={title:t,rows:[]};out.push(cur);}
            root.querySelectorAll('tr,h1,h2,h3,h4,span,div,p,b,strong,u').forEach(function(e){
              if(e.closest('#DIVInfoDadosConta'))return;
              if(e.tagName=='TR'){if(e.querySelector('tr'))return;var c=[].map.call(e.cells,txt),n=c.filter(function(x){return x;});if(!n.length)return;
                if(n.length==1&&caps(n[0])){sec(n[0]);return;}if(!cur)sec('');cur.rows.push(n.length==1?n:c);return;}
              if(e.closest('table')||e.querySelector('div,p,table,span'))return;var t=txt(e);if(caps(t)&&(!cur||cur.title!=t))sec(t);});
            out.filter(function(s){return s.rows.length;}).forEach(function(s){var o=all.filter(function(a){return a.title==s.title;})[0];
              if(!o){all.push(s);return;}var had={};o.rows.forEach(function(r){had[JSON.stringify(r)]=1;});
              s.rows.forEach(function(r){if(!had[JSON.stringify(r)])o.rows.push(r);});});});
            return all;})()"""
        // Menu "Consulta de dados" (read-only, unlike "Alteração de dados pessoais"); false when the link is missing.
        private const val TO_PERSONAL_JS = """(function(){if(!document.getElementById('MenuControl_lnkConsultaDados'))return false;
            __doPostBack('MenuControl${'$'}lnkConsultaDados','');return true;})()"""
        // Personal data page: label/value cell pairs of leaf rows, plus <label for=...> fields. Never reads password fields.
        private const val PERSONAL_JS = """(function(){var root=document.getElementById('center-middle')||document.body,o={};
            function t(e){return (e.innerText||'').replace(/\s+/g,' ').trim();}
            function val(e){var f=e.matches&&e.matches('input,select,textarea')?e:e.querySelector('input:not([type=hidden]):not([type=password]):not([type=submit]):not([type=button]):not([type=image]),select,textarea');
              if(!f)return t(e);if(f.tagName=='SELECT')return f.selectedIndex<0?'':f.options[f.selectedIndex].text.trim();
              if(f.type=='checkbox'||f.type=='radio')return f.checked?'Sim':'Não';return (f.value||'').trim();}
            function put(k,v){k=k.replace(/[:*\s]+$/,'').trim();if(k&&v&&k.length<50&&!/senha|password/i.test(k)&&!(k in o))o[k]=v;}
            root.querySelectorAll('tr').forEach(function(r){if(r.querySelector('tr')||r.closest('#DIVInfoDadosConta'))return;
              var c=[].filter.call(r.cells,function(x){return t(x)||x.querySelector('input,select,textarea');});
              for(var i=0;i+1<c.length;i+=2)put(t(c[i]),val(c[i+1]));});
            root.querySelectorAll('label[for]').forEach(function(l){var f=document.getElementById(l.htmlFor);if(f)put(t(l),val(f));});
            return o;})()"""
        const val TO_MONTHLY_JS = "__doPostBack('MenuControl\$lnkConsultaExtractos','')"
        private const val MONTH_LINKS = """[].filter.call(document.querySelectorAll('a'),function(a){return /^\d{1,2} de \S+ de \d{4}$/.test(a.innerText.trim());})"""
        const val MONTHS_JS = """$MONTH_LINKS.map(function(a){return a.innerText.trim();})"""
        /** The absolute address of a PDF shown inside the page (iframe, embed or object), or "". */
        const val EMBED_JS = """(function(){for(var e of document.querySelectorAll('iframe,frame,embed,object')){var u=e.src||e.data;if(u&&u.indexOf('http')==0&&u!=location.href)return u;}return '';})()"""

        /** Clicks month [i]: the site answers with a page whose script opens the PDF, which reaches the WebView's download listener. */
        fun monthClickJs(i: Int) = """(function(){var a=$MONTH_LINKS[$i];if(a)a.click();return !!a;})()"""

        // Page outline for fixing the parser when the site changes: tags, ids, classes and header text, digits masked.
        // Messages list (CaixaMsg.aspx): rows whose first cell is a date and that hold a link; bold = unread.
        // Links are kept in page order so a message is opened by its index.
        private const val MSG_LINKS_JS = """function __msgs(){var out=[];document.querySelectorAll('tr').forEach(function(r){
            if(r.querySelector('tr')||r.cells.length<2)return;var d=r.cells[0].innerText.trim();var a=r.querySelector('a');
            if(!a||!/^\d{1,2}[-\/.]\d{1,2}[-\/.]\d{4}$/.test(d))return;var w=getComputedStyle(a).fontWeight;
            out.push({date:d,subject:a.innerText.trim(),unread:w=='bold'||parseInt(w)>=600,a:a});});return out;}"""
        // Next-page link: a "seguinte/próxima/>" link, else the page number after the current (un-linked) one.
        private const val MSG_PAGER_JS = """function __next(){var as=[].slice.call(document.querySelectorAll('a'));
            var t=function(e){return (e.value||e.innerText||'').trim();};
            var x=document.getElementById('lnkNext');if(x)return x.offsetParent&&!x.disabled?x:null; // AforroNet's image button
            // AforroNet: <input type=button value="Seguinte>">
            var n=[].slice.call(document.querySelectorAll('a,input[type=button],input[type=submit],input[type=image],button')).filter(function(a){
              return !a.disabled&&/^(seguinte|pr[oó]xim[ao])?\s*(>|>>|»|›)?$/i.test(t(a)||a.alt||'')&&(t(a)||a.alt);})[0];if(n)return n;
            var nums=as.filter(function(a){return /^\d+$/.test(t(a));});if(!nums.length)return null;
            var box=nums[0].closest('tr,div,p')||document.body;
            var cur=[].filter.call(box.querySelectorAll('span,b,strong,font,td'),function(e){return /^\d+$/.test(t(e))&&!e.closest('a')&&!e.querySelector('a');})[0];
            var c=cur?parseInt(t(cur)):1;return nums.filter(function(a){return parseInt(t(a))==c+1;})[0]||null;}"""
        const val MSG_LIST_JS = """(function(){$MSG_LINKS_JS $MSG_PAGER_JS
            return {more:!!__next(),items:__msgs().map(function(m){return {date:m.date,subject:m.subject,unread:m.unread};})};})()"""
        const val MSG_NEXT_JS = """(function(){$MSG_PAGER_JS var n=__next();if(n)n.click();return !!n;})()"""
        /** Ticks message [i]'s checkbox and presses "Eliminar", only if it is still the expected message. */
        fun msgDeleteJs(i: Int, date: String, subject: String) = """(function(){${find(i, date, subject)}
            if(!m)return false;
            var c=m.a.closest('tr').querySelector('input[type=checkbox]');
            var b=document.querySelector('a[href*=confirm_delete]')||[].filter.call(document.querySelectorAll('input,button'),function(e){return /^eliminar$/i.test((e.value||e.innerText||'').trim());})[0];
            if(!c||!b)return false;window.confirm=function(){return true;};c.checked=true;b.click();return true;})()"""
        /** Confirms the site's own "are you sure?" pop-up, if one is showing; returns what it pressed, for the log. */
        const val MSG_CONFIRM_JS = """(function(){window.confirm=function(){return true;};
            var vis=function(e){return e.getClientRects().length>0&&getComputedStyle(e).visibility!='hidden';};
            // AforroNet: an in-page box "Deseja apagar esta(s) mensagem(s)?" with OK / Cancelar
            var okb=document.getElementById('bttOKvs1'); // its OK is an image link, shown by ShowMSGBOX()
            if(okb&&window.SummaryVisible==2){okb.click();return 'OK';}
            var q=[].filter.call(document.querySelectorAll('div,td,span,p,table'),function(e){return vis(e)&&/deseja apagar/i.test(e.innerText||'');}).pop();
            for(var e=q;e;e=e.parentElement){var ok=[].filter.call(e.querySelectorAll('button,input,a'),function(x){return vis(x)&&/^(ok|sim|confirmar)$/i.test((x.value||x.innerText||x.alt||'').trim());})[0];
              if(ok){ok.click();return 'OK';}}
            var b=[].filter.call(document.querySelectorAll('button,input[type=button],input[type=submit],a'),function(e){var t=(e.value||e.innerText||'').trim();
              return e.offsetParent!==null&&/^(sim|ok|confirmar|eliminar|yes)$/i.test(t)&&e.closest('[role=dialog],.ui-dialog,.modal,[id*=onfirm],[id*=opup],[class*=opup],[class*=ialog],[id*=ialog]');})[0];
            if(b){b.click();return (b.value||b.innerText).trim();}
            return 'none';})()"""
        fun msgOpenJs(i: Int, date: String? = null, subject: String? = null) =
            """(function(){${if (date == null || subject == null) "$MSG_LINKS_JS var m=__msgs()[$i];" else find(i, date, subject)}if(!m)return false;m.a.click();return true;})()"""
        /** Sets m to the row with this date and subject: at index [i] if it is still there, else wherever it moved (new messages shift the list). */
        private fun find(i: Int, date: String, subject: String) = """$MSG_LINKS_JS var all=__msgs(),d=${JSONObject.quote(date)},s=${JSONObject.quote(subject)};
            var is=function(x){return x&&x.date==d&&x.subject==s;};var m=is(all[$i])?all[$i]:all.filter(is)[0];"""

        // Message page: the smallest block that holds the subject plus some text past it (the body).
        fun msgBodyJs(subject: String) = """(function(s){var best=null;
            document.querySelectorAll('td,div,span,p,font').forEach(function(e){var t=e.innerText||'';
              if(t.indexOf(s)>=0&&(!best||t.length<best.innerText.length))best=e;});
            var e=best;while(e&&e.parentElement&&e.innerText.trim().length<s.length+40)e=e.parentElement;
            // the body itself usually sits in a read-only textarea or a frame, which innerText leaves out
            var body=[].map.call(document.querySelectorAll('textarea'),function(x){return x.value.trim();});
            [].forEach.call(document.querySelectorAll('iframe'),function(f){try{body.push(f.contentDocument.body.innerText.trim());}catch(x){}});
            body=body.filter(function(x){return x;});
            return body.length?body.join('\n\n'):(e?e.innerText.trim():'');})(${JSONObject.quote(subject)})"""

        // Paging controls of the messages page, for the log: links outside message rows, buttons, selects, scroll boxes.
        const val MSG_DIAG_JS = """(function(){function m(x){x=(x||'').replace(/\s+/g,' ').trim();return x.length>4?x.replace(/\d/g,'#').slice(0,60):x;}
            var o={rows:0,links:[],inputs:[],selects:[],scroll:[]};
            document.querySelectorAll('tr').forEach(function(r){if(!r.querySelector('tr')&&r.cells.length>1&&/^\d{1,2}-\d{1,2}-\d{4}$/.test((r.cells[0].innerText||'').trim()))o.rows++;});
            document.querySelectorAll('a').forEach(function(a){var r=a.closest('tr');if(r&&/^\d{1,2}-\d{1,2}-\d{4}$/.test((r.cells[0].innerText||'').trim()))return;
              o.links.push(m(a.innerText)+' => '+m((a.getAttribute('href')||'').slice(0,80)));});
            document.querySelectorAll('input:not([type=hidden]):not([type=checkbox]),button').forEach(function(e){o.inputs.push(e.tagName+'#'+e.id+' '+e.type+' '+m(e.value||e.innerText));});
            document.querySelectorAll('select').forEach(function(e){o.selects.push(e.id+': '+[].map.call(e.options,function(x){return m(x.text);}).join('|'));});
            document.querySelectorAll('div,td').forEach(function(e){var s=getComputedStyle(e);if(/auto|scroll/.test(s.overflowY)||/auto|scroll/.test(s.overflow))o.scroll.push(e.tagName+'#'+e.id+'.'+e.className+' h='+s.height);});
            return JSON.stringify(o);})()"""

        const val DIAG_JS = """(function(){function m(x){return (x||'').replace(/\d/g,'#').replace(/\s+/g,' ').trim().slice(0,120);}
            var o={url:location.pathname,title:document.title,frames:document.querySelectorAll('iframe,frame').length,tables:[],ids:[]};
            document.querySelectorAll('table').forEach(function(t){var r=t.rows[0];o.tables.push({id:t.id,cls:t.className,
              nested:!!t.querySelector('table'),rows:t.rows.length,cols:r?r.cells.length:0,head:m(r?r.innerText:'')});});
            document.querySelectorAll('[id]').forEach(function(e){if(o.ids.length<80&&e.offsetParent!==null&&!/^(__|ctl)/.test(e.id))o.ids.push(e.tagName.toLowerCase()+'#'+e.id);});
            o.text=m(document.body.innerText.slice(0,600));return JSON.stringify(o);})()"""
    }

    private val handler = Handler(Looper.getMainLooper())
    private var starts = 0
    private var submittedAt = -1
    private var finished = false
    private var targetLoads = 0
    private var parseTries = 0
    private var imported: Pair<List<Map<String, String>>, Map<String, String>>? = null // waiting for the personal data page

    init {
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        CookieManager.getInstance().removeAllCookies(null)
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { starts++; android.util.Log.i("AforroWeb", "load ${url.substringBefore('?')}") }
            override fun onPageFinished(view: WebView, url: String) = step(url)
        }
        handler.postDelayed({ finish(null, "Serviço indisponível! O site não respondeu a tempo.") }, 90_000)
        web.loadUrl(LOGIN)
    }

    private fun step(url: String) {
        if (finished) return
        when {
            imported != null -> web.evaluateJavascript(PERSONAL_JS) { j ->
                val o = runCatching { JSONObject(j) }.getOrNull()
                val extra = o?.keys()?.asSequence()?.associateWith(o::getString).orEmpty()
                android.util.Log.i("AforroWeb", "personal data fields: ${extra.keys}") // names only, for diagnosing site changes
                endImport(extra)
            }
            url.contains("Login.aspx", true) && submittedAt < 0 -> { submittedAt = starts; web.evaluateJavascript(loginJs(), null) }
            // Login page loaded again after we posted: wrong credentials. Never retry, to avoid locking the account.
            url.contains("Login.aspx", true) -> if (starts > submittedAt) finish(null, AUTH_FAILED)
            !url.startsWith(target, true) ->
                if (++targetLoads > 3) finish(null, "O site não abriu a página pedida.") else web.loadUrl(target)
            !parse -> finish(null, null)
            else -> parseTarget()
        }
    }

    private fun parseTarget() {
        web.evaluateJavascript(PARSE_JS) { json ->
                val o = runCatching { JSONObject(json) }.getOrNull()
                val rows = runCatching { Certs.tableToRows(toTable(o!!.getJSONArray("table"))) }.getOrDefault(emptyList())
                val info = o?.optJSONObject("info")?.let { i -> i.keys().asSequence().associateWith(i::getString) } ?: emptyMap()
                when {
                    rows.isNotEmpty() -> web.evaluateJavascript(DAILY_JS) { d -> // the daily extract is on this page too: save it, no second login
                        if (d.startsWith("[{")) Store.saveDaily(web.context, d)
                        imported = rows to info // same login: read the personal data too; the import never waits on it for long
                        handler.postDelayed({ endImport(emptyMap()) }, 20_000)
                        web.evaluateJavascript(TO_PERSONAL_JS) { ok -> if (ok != "true") endImport(emptyMap()) }
                    }
                    ++parseTries < 4 -> handler.postDelayed({ if (!finished) parseTarget() }, 2000) // table may be filled in by script
                    !diagnose -> finish(null, NO_TABLE)
                    else -> web.evaluateJavascript(DIAG_JS) { d ->
                        val cm = web.context.getSystemService(ClipboardManager::class.java)
                        cm.setPrimaryClip(ClipData.newPlainText("AforroNet", runCatching { JSONArray("[$d]").getString(0) }.getOrDefault(d)))
                        finish(null, "$NO_TABLE Diagnóstico (sem valores) copiado.")
                    }
                }
            }
    }

    // Fills the form; the site asks for two NIF digits at positions written in lbPrim_Pos / lbSeg_Pos ("2º", "3º"...).
    private fun loginJs() = """(function(){var nif=${JSONObject.quote(creds.nif)};
        function g(id){return document.getElementById(id);}
        function digit(id){var m=g(id).innerText.match(/\d+/);return nif.charAt(parseInt(m[0])-1);}
        g('txtIdentificacao').value=${JSONObject.quote(creds.user)};
        g('txtSenha').value=${JSONObject.quote(creds.pass)};
        g('dlPrim_Pos').value=digit('lbPrim_Pos');
        g('dlSeg_Pos').value=digit('lbSeg_Pos');
        g('btLoginAfr').click();})()"""

    private fun endImport(extra: Map<String, String>) {
        val (rows, info) = imported ?: return
        if (finished) return
        web.loadUrl(LOGOUT); finish(rows, null, info + extra.filterKeys { it !in info })
    }

    private fun toTable(a: JSONArray) = (0 until a.length()).map { i ->
        a.getJSONArray(i).let { r -> (0 until r.length()).map(r::getString) }
    }

    private fun finish(rows: List<Map<String, String>>?, err: String?, info: Map<String, String> = emptyMap()) {
        if (finished) return
        finished = true
        handler.removeCallbacksAndMessages(null)
        done(rows, info, err)
    }
}
