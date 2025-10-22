package net.penguin.dragblock

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import net.penguin.dragblock.model.Cell
import net.penguin.dragblock.model.Grid
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor() : ViewModel() {
    private val _gridState: MutableStateFlow<Grid> = MutableStateFlow(TEST_GRID)
    val gridState: StateFlow<Grid> = _gridState

    private val _puzzlePieces: MutableStateFlow<Grid> =
        MutableStateFlow(TEST_PUZZLE_PIECE)
    val puzzlePiece: StateFlow<Grid> = _puzzlePieces

    fun onBlockPlaced(positions: List<Pair<Int, Int>>) {
        _gridState.value = _gridState.value.copy(
            cells = _gridState.value.cells.mapIndexed { rowIndex, row ->
                row.mapIndexed { colIndex, col ->
                    if (positions.contains(rowIndex to colIndex)) {
                        col.copy(Cell.Type.FILLED)
                    } else {
                        col
                    }
                }
            }
        )
    }

    companion object {
        val TEST_GRID = Grid(
            cells = listOf(
                listOf(
                    Cell(Cell.Type.ACTIVE),
                    Cell(Cell.Type.ACTIVE)
                ),
                listOf(
                    Cell(Cell.Type.ACTIVE),
                    Cell(Cell.Type.ACTIVE)
                ),
            ),
        )

        val TEST_PUZZLE_PIECE = Grid(
            cells = listOf(
                listOf(
                    Cell(Cell.Type.ACTIVE),
                    Cell(Cell.Type.ACTIVE)
                ),
                listOf(
                    Cell(Cell.Type.ACTIVE),
                    Cell(Cell.Type.EMPTY)
                )
            )
        )
    }
}