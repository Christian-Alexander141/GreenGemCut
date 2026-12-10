package org.greengemcut.optimizer

import kotlin.math.abs

/**
 * Small linear programs: maximise `c · x` subject to `a_j · x <= b_j` for many constraints j and a few free
 * variables x (here at most 4: the size of a stone and its position).
 *
 * Solved through the dual problem `min b · y` subject to `Aᵀ y = c`, `y >= 0`, which has only as many rows as
 * there are variables: a dense simplex tableau with a handful of rows. Bland's rule prevents cycling.
 */
internal object LinearProgram {
    private const val EPS = 1e-10

    /** Returns the optimal x, or null if the problem is infeasible or unbounded. */
    fun maximize(
        c: DoubleArray,
        a: Array<DoubleArray>,
        b: DoubleArray,
    ): DoubleArray? {
        val d = c.size
        val m = a.size
        require(b.size == m && a.all { it.size == d })
        // Tableau rows: d equations Aᵀ y = c (sign-normalised so that the right side is >= 0), then the
        // objective row. Columns: m dual variables, d artificials, right side.
        val width = m + d + 1
        val rows = Array(d + 1) { DoubleArray(width) }
        for (i in 0 until d) {
            val sign = if (c[i] < 0) -1.0 else 1.0
            for (j in 0 until m) rows[i][j] = sign * a[j][i]
            rows[i][m + i] = 1.0
            rows[i][width - 1] = sign * c[i]
        }
        val basis = IntArray(d) { m + it }

        // Phase 1: minimise the sum of the artificials.
        val objective = rows[d]
        for (j in 0 until width) objective[j] = 0.0
        for (i in 0 until d) for (j in 0 until width) if (j < m || j == width - 1) objective[j] -= rows[i][j]
        if (!run(rows, basis, allowed = m + d)) return null
        if (-objective[width - 1] > 1e-8 * (1.0 + c.sumOf { abs(it) })) return null // dual infeasible: primal unbounded

        // Drive remaining artificials out of the basis where possible.
        for (i in 0 until d) {
            if (basis[i] < m) continue
            val column = (0 until m).firstOrNull { abs(rows[i][it]) > 1e-9 } ?: continue
            pivot(rows, basis, i, column)
        }

        // Phase 2: minimise b · y over the real columns.
        for (j in 0 until width) objective[j] = if (j < m) b[j] else 0.0
        for (i in 0 until d) {
            val column = basis[i]
            if (column < m) {
                val factor = objective[column]
                if (factor != 0.0) for (j in 0 until width) objective[j] -= factor * rows[i][j]
            }
        }
        if (!run(rows, basis, allowed = m)) return null

        // Primal solution: the simplex multipliers, from Bᵀ x = b_B over the basic real columns.
        val basic = basis.filter { it < m }
        if (basic.size < d) return solveDegenerate(c, a, b, basic)
        val matrix = Array(d) { i -> DoubleArray(d) { k -> a[basic[i]][k] } }
        val rhs = DoubleArray(d) { b[basic[it]] }
        return solve(matrix, rhs)
    }

    /** Simplex iterations on the objective row; columns >= [allowed] may not enter. False if unbounded. */
    private fun run(
        rows: Array<DoubleArray>,
        basis: IntArray,
        allowed: Int,
    ): Boolean {
        val d = basis.size
        val width = rows[0].size
        val objective = rows[d]
        var iterations = 0
        while (true) {
            // Bland's rule: lowest index with a negative reduced cost.
            val entering = (0 until allowed).firstOrNull { objective[it] < -EPS } ?: return true
            var leaving = -1
            var best = Double.POSITIVE_INFINITY
            for (i in 0 until d) {
                val coefficient = rows[i][entering]
                if (coefficient > EPS) {
                    val ratio = rows[i][width - 1] / coefficient
                    if (ratio < best - EPS || (abs(ratio - best) <= EPS && basis[i] < basis[leaving])) {
                        best = ratio
                        leaving = i
                    }
                }
            }
            if (leaving < 0) return false
            pivot(rows, basis, leaving, entering)
            if (++iterations > 100_000) return false
        }
    }

    private fun pivot(
        rows: Array<DoubleArray>,
        basis: IntArray,
        row: Int,
        column: Int,
    ) {
        val width = rows[0].size
        val pivotRow = rows[row]
        val factor = pivotRow[column]
        for (j in 0 until width) pivotRow[j] /= factor
        for (i in rows.indices) {
            if (i == row) continue
            val f = rows[i][column]
            if (f != 0.0) {
                val target = rows[i]
                for (j in 0 until width) target[j] -= f * pivotRow[j]
            }
        }
        basis[row] = column
    }

    /** Rare case of a degenerate basis: fall back to the active constraints in a least-squares sense. */
    private fun solveDegenerate(
        c: DoubleArray,
        a: Array<DoubleArray>,
        b: DoubleArray,
        basic: List<Int>,
    ): DoubleArray? {
        if (basic.isEmpty()) return null
        // Minimum-norm solution of the active constraints a_j · x = b_j.
        val d = c.size
        val k = basic.size
        val gram = Array(k) { i -> DoubleArray(k) { j -> (0 until d).sumOf { a[basic[i]][it] * a[basic[j]][it] } } }
        val weights = solve(gram, DoubleArray(k) { b[basic[it]] }) ?: return null
        return DoubleArray(d) { i -> (0 until k).sumOf { weights[it] * a[basic[it]][i] } }
    }

    /** Solves `matrix · x = rhs` by Gaussian elimination with partial pivoting; null if singular. */
    fun solve(
        matrix: Array<DoubleArray>,
        rhs: DoubleArray,
    ): DoubleArray? {
        val n = rhs.size
        val m = Array(n) { matrix[it].copyOf() }
        val r = rhs.copyOf()
        for (col in 0 until n) {
            val pivot = (col until n).maxBy { abs(m[it][col]) }
            if (abs(m[pivot][col]) < 1e-14) return null
            if (pivot != col) {
                val t = m[pivot]
                m[pivot] = m[col]
                m[col] = t
                val tr = r[pivot]
                r[pivot] = r[col]
                r[col] = tr
            }
            for (row in col + 1 until n) {
                val f = m[row][col] / m[col][col]
                if (f == 0.0) continue
                for (k in col until n) m[row][k] -= f * m[col][k]
                r[row] -= f * r[col]
            }
        }
        val x = DoubleArray(n)
        for (row in n - 1 downTo 0) {
            var sum = r[row]
            for (k in row + 1 until n) sum -= m[row][k] * x[k]
            x[row] = sum / m[row][row]
        }
        return x
    }
}
