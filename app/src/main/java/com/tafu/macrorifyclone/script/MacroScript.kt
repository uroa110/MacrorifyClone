package com.tafu.macrorifyclone.script

import android.content.Context
import com.tafu.macrorifyclone.engine.ImageDetector
import com.tafu.macrorifyclone.engine.TextDetector
import com.tafu.macrorifyclone.model.MacroAction
import com.tafu.macrorifyclone.service.ClickAccessibilityService
import com.tafu.macrorifyclone.util.GestureBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.yield

/**
 * Phase 11: MacroScript — ภาษาสคริปต์ subset แนว EMScript
 * รองรับ: var, ตัวเลข/สตริง/บูลีน/null, + - * / %, เปรียบเทียบ, && || !,
 * if/else, while, และ builtin: tap, longpress, swipe, wait, log,
 * findImage, clickImage, findText, clickText, lastX, lastY, random
 *
 * ตัวอย่าง:
 *   var i = 0
 *   while (i < 5) {
 *     if (clickImage("attack_btn")) { wait(800) } else { wait(2000) }
 *     i = i + 1
 *   }
 */

// ---------- Lexer ----------
private enum class T { NUM, STR, IDENT, TRUE, FALSE, NULL, VAR, IF, ELSE, WHILE,
    PLUS, MINUS, STAR, SLASH, PERCENT, ASSIGN, EQ, NEQ, LT, GT, LE, GE,
    AND, OR, NOT, LPAREN, RPAREN, LBRACE, RBRACE, COMMA, EOF }

private data class Tok(val type: T, val text: String, val line: Int)

private class Lexer(private val src: String) {
    private var i = 0; private var line = 1
    fun tokens(): List<Tok> {
        val out = mutableListOf<Tok>()
        while (i < src.length) {
            val c = src[i]
            when {
                c == '\n' -> { line++; i++ }
                c.isWhitespace() -> i++
                c == '#' -> { while (i < src.length && src[i] != '\n') i++ }
                c == '/' && i + 1 < src.length && src[i + 1] == '/' -> {
                    while (i < src.length && src[i] != '\n') i++
                }
                c.isDigit() -> {
                    val s = i
                    while (i < src.length && (src[i].isDigit() || src[i] == '.')) i++
                    out += Tok(T.NUM, src.substring(s, i), line)
                }
                c == '"' -> {
                    i++; val s = i
                    while (i < src.length && src[i] != '"') i++
                    out += Tok(T.STR, src.substring(s, i), line); i++
                }
                c.isLetter() || c == '_' -> {
                    val s = i
                    while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                    val w = src.substring(s, i)
                    out += Tok(when (w) {
                        "var" -> T.VAR; "if" -> T.IF; "else" -> T.ELSE; "while" -> T.WHILE
                        "true" -> T.TRUE; "false" -> T.FALSE; "null" -> T.NULL
                        else -> T.IDENT
                    }, w, line)
                }
                else -> {
                    val two = if (i + 1 < src.length) src.substring(i, i + 2) else ""
                    val tok = when (two) {
                        "==" -> Tok(T.EQ, two, line); "!=" -> Tok(T.NEQ, two, line)
                        "<=" -> Tok(T.LE, two, line); ">=" -> Tok(T.GE, two, line)
                        "&&" -> Tok(T.AND, two, line); "||" -> Tok(T.OR, two, line)
                        else -> null
                    }
                    if (tok != null) { out += tok; i += 2 } else {
                        out += Tok(when (c) {
                            '+' -> T.PLUS; '-' -> T.MINUS; '*' -> T.STAR; '/' -> T.SLASH
                            '%' -> T.PERCENT; '=' -> T.ASSIGN; '<' -> T.LT; '>' -> T.GT
                            '!' -> T.NOT; '(' -> T.LPAREN; ')' -> T.RPAREN
                            '{' -> T.LBRACE; '}' -> T.RBRACE; ',' -> T.COMMA
                            else -> throw ScriptError("อักขระไม่รู้จัก '$c' บรรทัด $line")
                        }, c.toString(), line); i++
                    }
                }
            }
        }
        out += Tok(T.EOF, "", line)
        return out
    }
}

// ---------- AST ----------
private sealed class Expr {
    class Num(val v: Double) : Expr()
    class Str(val v: String) : Expr()
    class Bool(val v: Boolean) : Expr()
    object Null : Expr()
    class Variable(val name: String) : Expr()
    class Binary(val op: T, val l: Expr, val r: Expr) : Expr()
    class Unary(val op: T, val e: Expr) : Expr()
    class Call(val name: String, val args: List<Expr>) : Expr()
}

private sealed class Stmt {
    class VarDecl(val name: String, val init: Expr) : Stmt()
    class Assign(val name: String, val value: Expr) : Stmt()
    class ExprStmt(val e: Expr) : Stmt()
    class If(val cond: Expr, val then: List<Stmt>, val els: List<Stmt>?) : Stmt()
    class While(val cond: Expr, val body: List<Stmt>) : Stmt()
}

class ScriptError(msg: String) : Exception(msg)

// ---------- Parser ----------
private class Parser(private val toks: List<Tok>) {
    private var p = 0
    private fun peek() = toks[p]
    private fun next() = toks[p++]
    private fun expect(t: T): Tok {
        if (peek().type != t) throw ScriptError("คาดว่า $t แต่เจอ '${peek().text}' บรรทัด ${peek().line}")
        return next()
    }
    private fun match(t: T): Boolean = if (peek().type == t) { p++; true } else false

    fun parseProgram(): List<Stmt> {
        val out = mutableListOf<Stmt>()
        while (peek().type != T.EOF) out += statement()
        return out
    }

    private fun block(): List<Stmt> {
        expect(T.LBRACE)
        val out = mutableListOf<Stmt>()
        while (peek().type != T.RBRACE && peek().type != T.EOF) out += statement()
        expect(T.RBRACE)
        return out
    }

    private fun statement(): Stmt = when (peek().type) {
        T.VAR -> { next(); val name = expect(T.IDENT).text; expect(T.ASSIGN)
            Stmt.VarDecl(name, expression()) }
        T.IF -> { next(); expect(T.LPAREN); val c = expression(); expect(T.RPAREN)
            val then = block()
            val els = if (match(T.ELSE)) {
                if (peek().type == T.IF) listOf(statement()) else block()
            } else null
            Stmt.If(c, then, els) }
        T.WHILE -> { next(); expect(T.LPAREN); val c = expression(); expect(T.RPAREN)
            Stmt.While(c, block()) }
        T.IDENT -> {
            if (toks[p + 1].type == T.ASSIGN) {
                val name = next().text; next(); Stmt.Assign(name, expression())
            } else Stmt.ExprStmt(expression())
        }
        else -> Stmt.ExprStmt(expression())
    }

    private fun expression(): Expr = or()
    private fun or(): Expr { var l = and(); while (match(T.OR)) l = Expr.Binary(T.OR, l, and()); return l }
    private fun and(): Expr { var l = equality(); while (match(T.AND)) l = Expr.Binary(T.AND, l, equality()); return l }
    private fun equality(): Expr {
        var l = comparison()
        while (peek().type == T.EQ || peek().type == T.NEQ) { val op = next().type; l = Expr.Binary(op, l, comparison()) }
        return l
    }
    private fun comparison(): Expr {
        var l = term()
        while (peek().type in listOf(T.LT, T.GT, T.LE, T.GE)) { val op = next().type; l = Expr.Binary(op, l, term()) }
        return l
    }
    private fun term(): Expr {
        var l = factor()
        while (peek().type == T.PLUS || peek().type == T.MINUS) { val op = next().type; l = Expr.Binary(op, l, factor()) }
        return l
    }
    private fun factor(): Expr {
        var l = unary()
        while (peek().type in listOf(T.STAR, T.SLASH, T.PERCENT)) { val op = next().type; l = Expr.Binary(op, l, unary()) }
        return l
    }
    private fun unary(): Expr = when (peek().type) {
        T.NOT -> { next(); Expr.Unary(T.NOT, unary()) }
        T.MINUS -> { next(); Expr.Unary(T.MINUS, unary()) }
        else -> primary()
    }
    private fun primary(): Expr {
        val t = next()
        return when (t.type) {
            T.NUM -> Expr.Num(t.text.toDouble())
            T.STR -> Expr.Str(t.text)
            T.TRUE -> Expr.Bool(true)
            T.FALSE -> Expr.Bool(false)
            T.NULL -> Expr.Null
            T.LPAREN -> { val e = expression(); expect(T.RPAREN); e }
            T.IDENT -> {
                if (peek().type == T.LPAREN) {
                    next(); val args = mutableListOf<Expr>()
                    if (peek().type != T.RPAREN) {
                        args += expression()
                        while (match(T.COMMA)) args += expression()
                    }
                    expect(T.RPAREN)
                    Expr.Call(t.text, args)
                } else Expr.Variable(t.text)
            }
            else -> throw ScriptError("ไวยากรณ์ผิดที่ '${t.text}' บรรทัด ${t.line}")
        }
    }
}

// ---------- Interpreter ----------
class Interpreter(
    private val ctx: Context,
    private val log: (String) -> Unit = {}
) {
    private val env = HashMap<String, Any?>()

    suspend fun run(source: String) {
        val stmts = Parser(Lexer(source).tokens()).parseProgram()
        env["lastX"] = 0.0; env["lastY"] = 0.0
        for (s in stmts) exec(s)
    }

    private suspend fun exec(s: Stmt) {
        yield() // ให้ cancel/stop จาก player ทำงานได้ทุก statement
        when (s) {
            is Stmt.VarDecl -> env[s.name] = eval(s.init)
            is Stmt.Assign -> {
                if (!env.containsKey(s.name)) throw ScriptError("ตัวแปร '${s.name}' ยังไม่ประกาศ")
                env[s.name] = eval(s.value)
            }
            is Stmt.ExprStmt -> eval(s.e)
            is Stmt.If -> {
                if (truthy(eval(s.cond))) { for (st in s.then) exec(st) }
                else { s.els?.let { for (st in it) exec(st) } }
            }
            is Stmt.While -> while (truthy(eval(s.cond))) {
                for (st in s.body) exec(st)
                yield()
            }
        }
    }

    private fun truthy(v: Any?): Boolean = when (v) {
        null -> false; is Boolean -> v; is Double -> v != 0.0; is String -> v.isNotEmpty()
        else -> true
    }

    private fun num(v: Any?): Double = (v as? Double)
        ?: throw ScriptError("ต้องการตัวเลขแต่ได้ $v")

    private suspend fun eval(e: Expr): Any? = when (e) {
        is Expr.Num -> e.v
        is Expr.Str -> e.v
        is Expr.Bool -> e.v
        Expr.Null -> null
        is Expr.Variable -> if (env.containsKey(e.name)) env[e.name]
            else throw ScriptError("ไม่รู้จักตัวแปร '${e.name}'")
        is Expr.Unary -> when (e.op) {
            T.NOT -> !truthy(eval(e.e))
            T.MINUS -> -num(eval(e.e))
            else -> throw ScriptError("unary ผิด")
        }
        is Expr.Binary -> {
            when (e.op) {
                T.AND -> truthy(eval(e.l)) && truthy(eval(e.r))
                T.OR -> truthy(eval(e.l)) || truthy(eval(e.r))
                else -> {
                    val l = eval(e.l); val r = eval(e.r)
                    when (e.op) {
                        T.PLUS -> if (l is String || r is String) "${disp(l)}${disp(r)}" else num(l) + num(r)
                        T.MINUS -> num(l) - num(r)
                        T.STAR -> num(l) * num(r)
                        T.SLASH -> num(l) / num(r)
                        T.PERCENT -> num(l) % num(r)
                        T.EQ -> l == r
                        T.NEQ -> l != r
                        T.LT -> num(l) < num(r)
                        T.GT -> num(l) > num(r)
                        T.LE -> num(l) <= num(r)
                        T.GE -> num(l) >= num(r)
                        else -> throw ScriptError("operator ผิด")
                    }
                }
            }
        }
        is Expr.Call -> callBuiltin(e.name, e.args.map { eval(it) })
    }

    private fun disp(v: Any?): String = when (v) {
        is Double -> if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
        else -> v.toString()
    }

    private suspend fun dispatch(action: MacroAction): Boolean {
        val svc = ClickAccessibilityService.instance ?: throw ScriptError("Accessibility Service ปิดอยู่")
        val g = GestureBuilder.build(action) ?: return false
        return svc.dispatchGestureSuspend(g)
    }

    private suspend fun callBuiltin(name: String, args: List<Any?>): Any? = when (name) {
        "tap" -> { dispatch(MacroAction.Tap(num(args[0]).toFloat(), num(args[1]).toFloat())); null }
        "longpress" -> {
            dispatch(MacroAction.LongPress(
                num(args[0]).toFloat(), num(args[1]).toFloat(),
                if (args.size > 2) num(args[2]).toLong() else 600
            )); null
        }
        "swipe" -> {
            val dur = if (args.size > 4) num(args[4]).toLong() else 300
            dispatch(MacroAction.MultiFingerGesture(listOf(listOf(
                MacroAction.TouchPoint(num(args[0]).toFloat(), num(args[1]).toFloat(), 0),
                MacroAction.TouchPoint(num(args[2]).toFloat(), num(args[3]).toFloat(), dur)
            )))); null
        }
        "wait" -> { delay(num(args[0]).toLong()); null }
        "log" -> { log(disp(args.getOrNull(0))); null }
        "random" -> (num(args[0]) + Math.random() * (num(args[1]) - num(args[0])))
        "findImage" -> {
            val p = ImageDetector.find(ctx, args[0] as String,
                if (args.size > 1) num(args[1]) else 0.8)
            if (p != null) { env["lastX"] = p.x.toDouble(); env["lastY"] = p.y.toDouble() }
            p != null
        }
        "clickImage" -> {
            val p = ImageDetector.find(ctx, args[0] as String,
                if (args.size > 1) num(args[1]) else 0.8)
            if (p != null) {
                env["lastX"] = p.x.toDouble(); env["lastY"] = p.y.toDouble()
                dispatch(MacroAction.Tap(p.x.toFloat(), p.y.toFloat())); true
            } else false
        }
        "findText" -> {
            val p = TextDetector.find(args[0] as String)
            if (p != null) { env["lastX"] = p.x.toDouble(); env["lastY"] = p.y.toDouble() }
            p != null
        }
        "clickText" -> {
            val p = TextDetector.find(args[0] as String)
            if (p != null) {
                env["lastX"] = p.x.toDouble(); env["lastY"] = p.y.toDouble()
                dispatch(MacroAction.Tap(p.x.toFloat(), p.y.toFloat())); true
            } else false
        }
        else -> throw ScriptError("ไม่รู้จักฟังก์ชัน '$name'")
    }
}
