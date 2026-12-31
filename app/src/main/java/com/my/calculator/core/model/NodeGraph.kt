package com.my.calculator.core.model

fun isFamily(el1: MathNode?, el2: MathNode?): Boolean {
    if (el1 == null || el2 == null) return false

    val parentEl: MathNode
    val childEl: MathNode
    if (el1.kind == NodeKind.ContainerOp) {
        parentEl = el1
        childEl = el2
    } else if (el2.kind == NodeKind.ContainerOp) {
        parentEl = el2
        childEl = el1
    } else {
        if (el1.kind == NodeKind.Container && el2.kind == NodeKind.Container) {
            return el1.parent === el2.parent
        } else {
            return false
        }
    }

    if (childEl.kind == NodeKind.Container) {
        return parentEl === childEl.parent
    }
    return false
}

data class LeftBlockResult(
    val stopNode: MathNode,
    val lastElement: MathNode?,
    val firstElement: MathNode?
)

fun getLeftBlock(left: MathNode): LeftBlockResult {
    var nextLeftNeighbor: MathNode = left
    var lastElement: MathNode? = null
    var firstElement: MathNode? = null
    var bracketCounter = 0

    if (nextLeftNeighbor.kind == NodeKind.BracketsOp) {
        bracketCounter -= 1
    } else if (nextLeftNeighbor.kind == NodeKind.BracketsClose) {
        bracketCounter += 1
    }

    while (
        nextLeftNeighbor.kind != NodeKind.Start &&
        bracketCounter >= 0 &&
        (nextLeftNeighbor.kind !in listOf(NodeKind.AdditiveOp, NodeKind.MultiOp, NodeKind.Sto) || bracketCounter > 0 ||
            nextLeftNeighbor.isExponentSign())
    ) {
        if (firstElement == null) {
            firstElement = nextLeftNeighbor
        }
        if (nextLeftNeighbor.kind == NodeKind.Container) {
            if (nextLeftNeighbor.isLastContainer) {
                nextLeftNeighbor = nextLeftNeighbor.parent!!
            } else {
                break
            }
        } else if (nextLeftNeighbor.kind == NodeKind.ContainerOp) {
            break
        }
        lastElement = nextLeftNeighbor
        nextLeftNeighbor = nextLeftNeighbor.left ?: break

        if (nextLeftNeighbor.kind == NodeKind.BracketsOp) {
            bracketCounter -= 1
        } else if (nextLeftNeighbor.kind == NodeKind.BracketsClose) {
            bracketCounter += 1
        }
    }

    return LeftBlockResult(nextLeftNeighbor, lastElement, firstElement)
}

/**
 * The base a power applies to when it is written as on paper: only the letter, number, bracket or
 * template just before the cursor, so that 3X² stays 3·X² and 2(X+1)² stays 2·(X+1)².
 * [getLeftBlock] would take the whole product including its coefficient.
 */
fun getPowerBase(left: MathNode): LeftBlockResult {
    fun from(first: MathNode) = LeftBlockResult(first.left!!, first, left)

    return when {
        left.kind == NodeKind.Var -> from(left)
        left.isNumberPart() -> {
            var first = left
            while (first.left?.let { it.isNumberPart() || it.isExponentSign() } == true) first = first.left!!
            from(first)
        }
        left.kind == NodeKind.BracketsClose -> {
            var depth = 0
            var node: MathNode? = left
            while (node != null) {
                if (node.kind == NodeKind.BracketsClose) depth++
                if (node.kind == NodeKind.BracketsOp) depth--
                if (depth == 0) break
                node = node.left
            }
            if (node != null) from(node) else getLeftBlock(left)
        }
        left.kind == NodeKind.Container && left.isLastContainer -> from(left.parent!!)
        else -> getLeftBlock(left)
    }
}

/** A digit, the decimal point or the ×10 of scientific notation. */
private fun MathNode.isNumberPart(): Boolean =
    kind == NodeKind.Int || (kind == NodeKind.PointOp && (expr == "." || expr == "e"))

/** The minus of 1.6×10⁻¹⁹ belongs to the number, not to a subtraction. */
private fun MathNode.isExponentSign(): Boolean =
    kind == NodeKind.AdditiveOp && expr == "-" && left?.let { it.kind == NodeKind.PointOp && it.expr == "e" } == true
