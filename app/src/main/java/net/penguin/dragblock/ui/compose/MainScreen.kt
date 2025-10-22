package net.penguin.dragblock.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.penguin.dragblock.MainViewModel
import net.penguin.dragblock.model.Cell
import net.penguin.dragblock.model.Grid
import net.penguin.dragblock.ui.theme.DragBlockTheme
import net.penguin.dragblock.ui.theme.sizes
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val PUZZLE_PIECE_DRAG_DEVIATION = 200
private const val PUZZLE_PIECE_TOLERANCE_THRESHOLD = 200

sealed class PuzzlePieceAction {
    data class OnDrag(val offset: Offset) : PuzzlePieceAction()
    data object OnDragEnd : PuzzlePieceAction()
    data class OnGlobalPositionChanged(val position: Pair<Int, Int>, val center: Offset) :
        PuzzlePieceAction()
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = hiltViewModel()
) {
    val puzzlePiece by viewModel.puzzlePiece.collectAsStateWithLifecycle()
    val grid by viewModel.gridState.collectAsStateWithLifecycle()

    var puzzlePieceOffset by remember { mutableStateOf(Offset.Zero) }
    val puzzlePiecesCenter = remember {
        mutableStateListOf<MutableList<Offset>>().apply {
            repeat(puzzlePiece.cells.size) {
                val row = MutableList(puzzlePiece.cells[it].size) { Offset.Zero }
                add(row)
            }
        }
    }
    val cellsCenter = remember {
        mutableStateListOf<MutableList<Offset>>().apply {
            repeat(grid.cells.size) {
                val row = MutableList(grid.cells[it].size) { Offset.Zero }
                add(row)
            }
        }
    }
    val hoveredCellPositions by remember {
        derivedStateOf { mutableStateListOf<Pair<Int, Int>>() }
    }

    Surface(modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            PuzzlePieces(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .zIndex(1f),
                puzzlePiece = puzzlePiece,
                currentPieceOffset = puzzlePieceOffset,
                onAction = {
                    when (it) {
                        PuzzlePieceAction.OnDragEnd -> {
                            if (hoveredCellPositions.isNotEmpty()) {
                                viewModel.onBlockPlaced(hoveredCellPositions)
                                puzzlePieceOffset = Offset.Zero
                            } else {
                                puzzlePieceOffset = Offset.Zero
                            }
                        }

                        is PuzzlePieceAction.OnDrag -> {
                            puzzlePieceOffset += if (puzzlePieceOffset == Offset.Zero) {
                                Offset(
                                    x = it.offset.x + PUZZLE_PIECE_DRAG_DEVIATION,
                                    y = it.offset.y
                                )
                            } else {
                                it.offset
                            }
                        }

                        is PuzzlePieceAction.OnGlobalPositionChanged -> {
                            puzzlePiecesCenter[it.position.first][it.position.second] = it.center
                        }
                    }
                }
            )

            Grid(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                gridState = grid,
                hoveredCellIndexes = hoveredCellPositions,
                onCellPositioned = { position, rect ->
                    cellsCenter[position.first][position.second] = rect.center
                }
            )
        }
    }

    LaunchedEffect(puzzlePieceOffset, cellsCenter, puzzlePiece) {
        if (hoveredCellPositions.isNotEmpty() || puzzlePieceOffset == Offset.Zero) {
            println("cleared list")
            hoveredCellPositions.clear()
        }

        val currentHoveredPositions =
            getCurrentHoveredPositions(
                grid = grid,
                puzzlePiece = puzzlePiece,
                gridCellsCenter = cellsCenter,
                puzzlePiecesCenter = puzzlePiecesCenter
            )

        if (isValidShape(puzzlePiecesCenter, currentHoveredPositions)) {
            hoveredCellPositions.addAll(currentHoveredPositions)
            println("currentHoveredIndexes $currentHoveredPositions")
        }
    }
}

private fun getCurrentHoveredPositions(
    grid: Grid,
    puzzlePiece: Grid,
    gridCellsCenter: List<List<Offset>>,
    puzzlePiecesCenter: List<List<Offset>>
): MutableList<Pair<Int, Int>> {
    val currentHoveredPositions: MutableList<Pair<Int, Int>> = mutableListOf()
    puzzlePiece.cells.forEachIndexed { puzzleRowIndex, puzzleRow ->
        puzzleRow
            .filter { it.type == Cell.Type.ACTIVE }
            .forEachIndexed { puzzleColIndex, _ ->
                var closestDistance = Float.MAX_VALUE
                var closestPosition: Pair<Int, Int>? = null

                grid.cells.forEachIndexed { gridRowIndex, gridRow ->
                    gridRow
                        .filter { it.type == Cell.Type.ACTIVE }
                        .mapIndexed { gridColIndex, gridOffset ->
                            val distance = calculateDistance(
                                puzzlePiecesCenter[puzzleRowIndex][puzzleColIndex],
                                gridCellsCenter[gridRowIndex][gridColIndex]
                            ).takeIf { it <= PUZZLE_PIECE_TOLERANCE_THRESHOLD }
                            if (!currentHoveredPositions.contains(gridRowIndex to gridColIndex) && distance?.let { it < closestDistance } ?: false) {
                                closestDistance = distance
                                closestPosition = gridRowIndex to gridColIndex
                            }
                        }
                }

                closestPosition?.let {
                    currentHoveredPositions.add(it)
                }
            }
    }

    return currentHoveredPositions
}

private fun isValidShape(
    puzzlePiecesCenter: List<List<Offset>>,
    currentHoveredPositions: MutableList<Pair<Int, Int>>
): Boolean {
    val puzzleRows = puzzlePiecesCenter.size
    val puzzleCols = puzzlePiecesCenter.firstOrNull()?.size ?: 0

    val groupedByRow = currentHoveredPositions.groupBy { it.first }
    val hoveredRows = groupedByRow.size
    val hoveredCols = groupedByRow.values.maxOfOrNull { it.size } ?: 0

    return hoveredRows == puzzleRows && hoveredCols == puzzleCols
}

private fun calculateDistance(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return sqrt(dx * dx + dy * dy)
}

@Composable
private fun PuzzlePieces(
    modifier: Modifier = Modifier,
    puzzlePiece: Grid,
    currentPieceOffset: Offset,
    onAction: (PuzzlePieceAction) -> Unit
) {
    Box(modifier = modifier) {
        Column(
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column {
                (puzzlePiece.cells).forEachIndexed { rowIndex, row ->
                    Row {
                        row.forEachIndexed { colIndex, col ->
                            Cell(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            currentPieceOffset.x.roundToInt(),
                                            currentPieceOffset.y.roundToInt()
                                        )
                                    }
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                onAction(PuzzlePieceAction.OnDrag(dragAmount))
                                            },
                                            onDragEnd = {
                                                onAction(PuzzlePieceAction.OnDragEnd)
                                            }
                                        )
                                    }
                                    .onGloballyPositioned {
                                        onAction(
                                            PuzzlePieceAction.OnGlobalPositionChanged(
                                                position = rowIndex to colIndex,
                                                center = it.boundsInRoot().center
                                            )
                                        )
                                    },
                                type = puzzlePiece.cells[rowIndex][colIndex].type,
                                isHighlighted = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Grid(
    modifier: Modifier = Modifier,
    gridState: Grid,
    hoveredCellIndexes: List<Pair<Int, Int>>,
    onCellPositioned: (Pair<Int, Int>, Rect) -> Unit
) {
    Box(modifier) {
        Column(modifier = Modifier.align(Alignment.Center)) {
            (gridState.cells).forEachIndexed { rowIndex, row ->
                Row {
                    row.forEachIndexed { colIndex, col ->
                        Cell(
                            modifier = Modifier
                                .onGloballyPositioned {
                                    onCellPositioned(rowIndex to colIndex, it.boundsInRoot())
                                },
                            type = gridState.cells[rowIndex][colIndex].type,
                            isHighlighted = hoveredCellIndexes.contains(rowIndex to colIndex),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(
    modifier: Modifier = Modifier,
    type: Cell.Type,
    isHighlighted: Boolean,
) {
    val boxModifier = modifier
        .size(MaterialTheme.sizes.blockSize)
        .then(
            when (type) {
                Cell.Type.ACTIVE -> Modifier
                    .background(
                        if (isHighlighted) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    )
                    .border(width = 1.dp, color = MaterialTheme.colorScheme.primary)

                Cell.Type.EMPTY -> Modifier
                Cell.Type.OBSTACLE -> Modifier.background(Color.Gray)
                Cell.Type.FILLED -> Modifier
                    .background(MaterialTheme.colorScheme.secondary)
            }
        )

    Box(boxModifier)
}

@Preview
@Composable
private fun MainScreenPreview() {
    DragBlockTheme {
        MainScreen()
    }
}