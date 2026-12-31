package com.my.calculator.core.math

/**
 * Operator priority follows the Casio fx-991ES PLUS, from strongest to weakest:
 * postfix (x!), power, negative sign, implied multiplication (2π, 2(3)), nCr / nPr,
 * × ÷, + −. Closing brackets that are missing at the end of a line or a template are optional.
 */
class Parser(private val tokens: List<Token>) {
    private var current = 0

    fun parse(): AstNode {
        val expr = parseExpression()
        if (!isAtEnd()) {
            val t = peek()
            throw IllegalArgumentException("Unexpected token '${t.text}' at position ${t.position}")
        }
        return expr
    }

    private fun parseExpression(): AstNode = parseAdditive()

    private fun parseAdditive(): AstNode {
        var expr = parseMultiplicative()
        while (!isAtEnd()) {
            expr = when {
                match(TokenType.PLUS) -> BinaryOpNode(BinaryOp.ADD, expr, parseMultiplicative())
                match(TokenType.MINUS) -> BinaryOpNode(BinaryOp.SUBTRACT, expr, parseMultiplicative())
                else -> break
            }
        }
        return expr
    }

    private fun parseMultiplicative(): AstNode {
        var expr = parseCombinatorics()
        while (!isAtEnd()) {
            expr = when {
                match(TokenType.STAR) -> BinaryOpNode(BinaryOp.MULTIPLY, expr, parseCombinatorics())
                match(TokenType.SLASH) -> BinaryOpNode(BinaryOp.DIVIDE, expr, parseCombinatorics())
                else -> break
            }
        }
        return expr
    }

    private fun parseCombinatorics(): AstNode {
        var expr = parseImplied()
        while (!isAtEnd()) {
            expr = when {
                match(TokenType.CHOOSE) -> FunctionCallNode("nCr", listOf(expr, parseImplied()))
                match(TokenType.PERMUTE) -> FunctionCallNode("nPr", listOf(expr, parseImplied()))
                else -> break
            }
        }
        return expr
    }

    private fun parseImplied(): AstNode {
        var expr = parseUnaryMinus()
        while (!isAtEnd() && canStartPrimary(peek())) {
            // "1.2.3" must not silently become 1.2 × 0.3.
            if (previous().type == TokenType.NUMBER && peek().type == TokenType.NUMBER) {
                throw IllegalArgumentException("Two numbers in a row at position ${peek().position}")
            }
            expr = BinaryOpNode(BinaryOp.MULTIPLY, expr, parsePower())
        }
        return expr
    }

    private fun parseUnaryMinus(): AstNode {
        return when {
            match(TokenType.MINUS) -> UnaryOpNode(UnaryOp.NEGATE, parseUnaryMinus())
            match(TokenType.PLUS) -> parseUnaryMinus()
            else -> parsePower()
        }
    }

    private fun parsePower(): AstNode {
        val expr = parsePostfix()
        if (match(TokenType.CARET)) {
            // Right-associative power
            val right = parseUnaryMinus()
            return BinaryOpNode(BinaryOp.POWER, expr, right)
        }
        return expr
    }

    private fun parsePostfix(): AstNode {
        var expr = parsePrimary()
        while (match(TokenType.BANG)) {
            expr = UnaryOpNode(UnaryOp.FACTORIAL, expr)
        }
        return expr
    }

    private fun parsePrimary(): AstNode {
        // advance() stands still at the end, so "sin(" or "5+" would recurse for ever.
        if (isAtEnd()) throw IllegalArgumentException("Unexpected end of line")
        val t = advance()
        return when (t.type) {
            TokenType.NUMBER -> NumberNode(t.numberValue)
            TokenType.PLACEHOLDER -> PlaceholderNode(t.text)
            TokenType.IDENTIFIER -> {
                if (match(TokenType.LPAREN)) {
                    val args = mutableListOf<AstNode>()
                    if (!check(TokenType.RPAREN)) {
                        do {
                            args.add(parseExpression())
                        } while (match(TokenType.COMMA))
                    }
                    closeBracket()
                    FunctionCallNode(t.text, args)
                } else {
                    IdentifierNode(t.text)
                }
            }
            TokenType.LPAREN -> {
                val expr = parseExpression()
                closeBracket()
                expr
            }
            TokenType.LBRACKET -> {
                val inner = parseExpression()
                consume(TokenType.RBRACKET, "Expected ']' after expression")
                var result: AstNode = inner
                while (match(TokenType.LBRACKET)) {
                    val index = parseExpression()
                    consume(TokenType.RBRACKET, "Expected ']' after index")
                    result = MatrixIndexNode(result, index)
                }
                result
            }
            else -> throw IllegalArgumentException("Unexpected token '${t.text}' at position ${t.position}")
        }
    }

    /** ")" may be left out before "=", before the end of a template box and before ",". */
    private fun closeBracket() {
        if (match(TokenType.RPAREN)) return
        if (isAtEnd() || peek().type == TokenType.RBRACKET || peek().type == TokenType.COMMA) return
        throw IllegalArgumentException("Expected ')' at position ${peek().position}")
    }

    private fun canStartPrimary(t: Token): Boolean {
        return when (t.type) {
            TokenType.NUMBER,
            TokenType.IDENTIFIER,
            TokenType.PLACEHOLDER,
            TokenType.LPAREN,
            TokenType.LBRACKET -> true
            else -> false
        }
    }

    private fun match(type: TokenType): Boolean {
        if (check(type)) {
            advance()
            return true
        }
        return false
    }

    private fun check(type: TokenType): Boolean {
        if (isAtEnd()) return type == TokenType.EOF
        return peek().type == type
    }

    private fun advance(): Token {
        if (!isAtEnd()) current++
        return previous()
    }

    private fun isAtEnd(): Boolean = current >= tokens.size || peek().type == TokenType.EOF

    private fun peek(): Token = tokens[current]

    private fun previous(): Token = tokens[(current - 1).coerceAtLeast(0)]

    private fun consume(type: TokenType, message: String): Token {
        if (check(type)) return advance()
        val pos = if (current < tokens.size) peek().position else -1
        throw IllegalArgumentException("$message at position $pos")
    }
}
