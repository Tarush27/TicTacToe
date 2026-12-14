package com.example.tictactoe

import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tictactoe.ui.theme.AppTheme
import com.example.tictactoe.ui.theme.TicTacToeTheme
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.PropertyName
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var selectedTheme by rememberSaveable { mutableStateOf(AppTheme.DEFAULT) }
            TicTacToeTheme(appTheme = selectedTheme) {
                Scaffold(
                    topBar = {
                        TopAppBar(title = {
                            Text(
                                "TicTacToe"
                            )
                        }, actions = {
                            MinimalDropdownMenu(onThemeSelected = { selectedTheme = it })
                        })
                    }


                ) { innerPadding ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        TicTacToeApp()
                    }

                }
            }
        }
    }
}

@Composable
fun MinimalDropdownMenu(onThemeSelected: (AppTheme) -> Unit) {
    var expanded by rememberSaveable() { mutableStateOf(false) }
    Box(
        modifier = Modifier.padding(16.dp)
    ) {
        IconButton(onClick = { expanded = !expanded }) {
            Icon(Icons.Default.MoreVert, contentDescription = "More options")
        }
        DropdownMenu(
            expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Default Theme") }, onClick = {
                onThemeSelected(AppTheme.DEFAULT)
                expanded = false
            })
            DropdownMenuItem(text = { Text("Red Theme") }, onClick = {
                onThemeSelected(AppTheme.RED)
                expanded = false
            })
            DropdownMenuItem(text = { Text("Yellow Theme") }, onClick = {
                onThemeSelected(AppTheme.YELLOW)
                expanded = false
            })
        }
    }
}


private val winningCells = listOf(
    listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), // rows
    listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8), // columns
    listOf(0, 4, 8), listOf(2, 4, 6)                  // diagonals
)

private fun checkWinningCell(
    board: List<Player?>, player: Player
): Boolean = winningCells.any { cell ->
    cell.all { index -> board[index] == player }
}


private fun validBoard(board: List<Player?>): Boolean =
    board.size == 9 && board.count { it == Player.X } <= 5 && board.count { it === Player.O } <= 4 && !(checkWinningCell(
        board, Player.X
    ) && checkWinningCell(board, Player.O))

fun checkWinner(board: List<Player?>): Player? = when {
    checkWinningCell(board, Player.X) && checkWinningCell(board, Player.O) -> null
    checkWinningCell(board, Player.X) -> Player.X
    checkWinningCell(board, Player.O) -> Player.O
    else -> null
}

fun gamePhase(board: List<Player?>): GamePhase = when {
    checkWinner(board) != null -> GamePhase.WON
    board.all { it != null } -> GamePhase.DRAW
    else -> GamePhase.PLAYING
}

class TicTacToeState private constructor(
    val cells: List<Player?>, val currentPlayer: Player?, val gameStat: GameStat
) {
    val gamePhase: GamePhase
        get() = gamePhase(cells)

    val winner: Player?
        get() = checkWinner(cells)

    companion object {

        fun getValidTicTacToeState(
            cells: List<Player?>, currentPlayer: Player?, gameStat: GameStat
        ): TicTacToeState? {
            if (!validBoard(cells)) return null
            Log.d("Main_Activity", "TIC_TAC_TOE valid board: ${validBoard(cells)}")
            val xPlayerCount = cells.count { it == Player.X }
            val oPlayerCount = cells.count { it == Player.O }

            Log.d("Main_Activity", "TIC_TAC_TOE x player count: $xPlayerCount")
            Log.d("Main_Activity", "TIC_TAC_TOE o player count: $oPlayerCount")

            return when (gamePhase(cells)) {
                GamePhase.PLAYING -> {
                    val player = currentPlayer ?: return null

                    Log.d("Main_Activity", "TIC_TAC_TOE player: $player")

                    val isNextPlayer = when (player) {
                        Player.X -> xPlayerCount == oPlayerCount
                        Player.O -> xPlayerCount == oPlayerCount + 1
                    }

                    Log.d("Main_Activity", "TIC_TAC_TOE nextPlayer: $isNextPlayer")

                    if (isNextPlayer) {
                        TicTacToeState(cells.toList(), player, gameStat)
                    } else null
                }

                GamePhase.WON -> {
                    if (currentPlayer != null) return null

                    val winningPlayer = when (checkNotNull(checkWinner(cells))) {
                        Player.X -> xPlayerCount == oPlayerCount + 1
                        Player.O -> xPlayerCount == oPlayerCount
                    }

                    Log.d("Main_Activity", "TIC_TAC_TOE winning player: $winningPlayer")

                    if (winningPlayer) TicTacToeState(cells.toList(), null, gameStat) else null
                }

                GamePhase.DRAW -> {
                    if (currentPlayer != null) return null

                    if (xPlayerCount != 5 && oPlayerCount != 4) return null

                    TicTacToeState(cells.toList(), null, gameStat)
                }
            }
        }

        fun initialState(): TicTacToeState = getValidTicTacToeState(
            cells = List(9) { null }, currentPlayer = Player.X, gameStat = GameStat()
        )!!


    }
}

@Composable
fun TicTacToeApp() {

    val databaseReference: DatabaseReference = Firebase.database.reference
    val context = LocalContext.current


    val machine = rememberSaveable(saver = TicTacToeMachine.Saver) { TicTacToeMachine() }

    val ticTacToeUiState by machine.state.collectAsState()

//    fun updateGameStateToFirebase(uiState: TicTacToeUiState) {
//        val gameStat = GameStat(
//            x_wins = uiState.gameStat.x_wins,
//            o_wins = uiState.gameStat.o_wins,
//            draws = uiState.gameStat.draws
//        )
//        val gameState = GameState(
//            board = uiState.ticTacToeData.board.map { it?.name ?: "" },
//            currentPlayer = uiState.ticTacToeData.currentPlayer.name,
//            stats = gameStat,
//            gamePhase = uiState.gamePhase.name,
//            winner = uiState.winner?.name ?: ""
//        )
//
//        databaseReference.child("games").child("123").setValue(
//            gameState
//        ) { error, _ -> if (error == null) println("Success") else println("db ref error : $error") }
//    }

    DisposableEffect(Unit) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val remoteGameState = snapshot.getValue(GameState::class.java)

                Log.d("MainActivity_frd", "onDataChange:  $remoteGameState")

                if (remoteGameState != null) {
                    val updatedGameBoard: List<Player?> = remoteGameState.board.map {
                        when (it) {
                            "X" -> Player.X
                            "O" -> Player.O
                            else -> null
                        }
                    }

                    val latestPlayer =
                        if (remoteGameState.currentPlayer == "O") Player.O else Player.X
                    val remoteGamePhase = GamePhase.valueOf(remoteGameState.gamePhase)
                    val remoteWinner: Player? = when (remoteGameState.winner) {
                        "X" -> Player.X
                        "O" -> Player.O
                        else -> null
                    }

//                    val updatedUIState = TicTacToeUiState(
//                        TicTacToeData(board = updatedGameBoard, currentPlayer = latestPlayer),
//                        gameStat = remoteGameState.stats,
//                        gamePhase = remoteGamePhase,
//                        winner = remoteWinner
//                    )

//                    machine.updateStateMachineFromFirebase(updatedUIState)
                }

            }


            override fun onCancelled(error: DatabaseError) {
                Log.d("MainActivity_frd", "databaseError: $error")
            }

        }
        databaseReference.child("games").child("123").addValueEventListener(listener)

        onDispose {
            databaseReference.child("games").child("123").removeEventListener(listener)
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {

        Row(
            Modifier.padding(end = 10.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GameStatsRail(
                    ticTacToeUiState.gameStat.x_wins,
                    ticTacToeUiState.gameStat.o_wins,
                    ticTacToeUiState.gameStat.draws,
                    currentPlayer = ticTacToeUiState.currentPlayer
                )
                RestartGameLandscape {
                    machine.reset()
                }
            }
            GameBoardLandscape(
                board = ticTacToeUiState.cells, onCellClick = { position ->
                    machine.makeMove(position)
                })
        }


    } else {
        Column(
            Modifier.padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GameStats(
                ticTacToeUiState.gameStat.x_wins,
                ticTacToeUiState.gameStat.o_wins,
                ticTacToeUiState.gameStat.draws
            )
            GameBoard(board = ticTacToeUiState.cells, onCellClick = { position ->
                machine.makeMove(position)
            })
            PlayerType(currentPlayer = ticTacToeUiState.currentPlayer)
            Spacer(Modifier.padding(top = 40.dp))
            RestartGame {
                machine.reset()
            }
        }
    }

    LaunchedEffect(ticTacToeUiState.gamePhase) {
        when (ticTacToeUiState.gamePhase) {
            GamePhase.WON -> {
                Toast.makeText(context, "${ticTacToeUiState.winner} wins", Toast.LENGTH_SHORT)
                    .show()
            }

            GamePhase.DRAW -> {
                Toast.makeText(context, " It's a draw", Toast.LENGTH_SHORT).show()
            }

            GamePhase.PLAYING -> Unit
        }
    }

//    LaunchedEffect(ticTacToeUiState) {
//        updateGameStateToFirebase(ticTacToeUiState)
//    }
}

@Preview(showBackground = true)
@Composable
fun TicTacToePreview() {
    TicTacToeTheme {
        TicTacToeApp()
    }
}

@Composable
fun GameStats(xWins: Long, oWins: Long, drawCount: Long) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(top = 25.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    painterResource(R.drawable.ic_circle),
                    contentDescription = "noughts",
                    Modifier.size(40.dp),
                    tint = Color(0xFF40BAD0)
                )
                Spacer(Modifier.padding(top = 5.dp))
                Text(
                    text = if (oWins > 0) "$oWins wins" else "$oWins win",
                    color = Color(0xFF40BAD0),
                    fontSize = 20.sp,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    painterResource(R.drawable.ic_cross),
                    contentDescription = "cross",
                    Modifier.size(40.dp),
                    tint = Color(0xFF3E88CE)
                )
                Spacer(Modifier.padding(top = 5.dp))
                Text(
                    text = if (xWins > 0) "$xWins wins" else "$xWins win",
                    color = Color(0xFF3E88CE),
                    fontSize = 20.sp,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    painterResource(R.drawable.ic_balance),
                    contentDescription = "noughts",
                    Modifier.size(40.dp),
                    tint = if (isSystemInDarkTheme()) Color.Gray else Color.DarkGray.copy(alpha = 0.5f)
                )
                Spacer(Modifier.padding(top = 5.dp))
                Text(
                    text = "$drawCount draw",
                    color = if (isSystemInDarkTheme()) Color.Gray else Color.DarkGray.copy(alpha = 0.5f),
                    fontSize = 20.sp,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}


@Composable
fun GameBoard(board: List<Player?>, onCellClick: (Int) -> Unit) {
    Surface(
        Modifier.padding(start = 35.dp, end = 35.dp, top = 40.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (isSystemInDarkTheme()) Color(0xFF36343B) else Color(0xFFE3DCE8),
        border = if (isSystemInDarkTheme()) BorderStroke(
            1.dp, color = Color(0xFF36343B)
        ) else BorderStroke(1.dp, color = Color(0xFFE3DCE8))
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.aspectRatio(1f),
            contentPadding = PaddingValues(20.dp),
            userScrollEnabled = false
        ) {
            items(9) { pos ->
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .padding(5.dp)
                        .shadow(elevation = 8.dp, shape = RoundedCornerShape(20.dp))
                        .background(
                            MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp)
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(30.dp)
                        )
                        .clickable { onCellClick(pos) }, contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = board[pos]?.name ?: "",
                        fontSize = 30.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

            }
        }
    }

}

@Composable
fun PlayerType(currentPlayer: Player?) {
    Surface(
        shape = RoundedCornerShape(50.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 35.dp),
        border = BorderStroke(width = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (currentPlayer == Player.X) Color(0xFF3A86FF) else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Player X",
                    tint = if (currentPlayer == Player.X) Color.White else Color(0xFF3A86FF),
                    modifier = Modifier.size(28.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (currentPlayer == Player.O) Color(0xFF3A86FF) else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Circle,
                    contentDescription = "Player O",
                    tint = if (currentPlayer == Player.O) Color.White else Color(0xFF3A86FF),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}


@Composable
fun RestartGame(onReset: () -> Unit) {
    Button(
        {
            onReset()
        }, Modifier
            .fillMaxWidth()
            .padding(start = 25.dp, end = 25.dp)
    ) {
        Text(text = "Restart", Modifier.padding(5.dp), fontSize = 20.sp)
    }
}


@Composable
fun GameStatsRail(xWins: Long, oWins: Long, drawCount: Long, currentPlayer: Player?) {
    Surface() {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(30.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painterResource(R.drawable.ic_circle),
                        contentDescription = "noughts",
                        Modifier.size(40.dp),
                        tint = Color(0xFF40BAD0)
                    )
                    Text(
                        text = if (oWins > 0) "$oWins wins" else "$oWins win",
                        color = Color(0xFF40BAD0),
                        fontSize = 20.sp,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painterResource(R.drawable.ic_cross),
                        contentDescription = "cross",
                        Modifier.size(40.dp),
                        tint = Color(0xFF3E88CE)
                    )
                    Text(
                        text = if (xWins > 0) "$xWins wins" else "$xWins win",
                        color = Color(0xFF3E88CE),
                        fontSize = 20.sp,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.padding(top = 15.dp))
            Icon(
                painterResource(R.drawable.ic_balance),
                contentDescription = "balance",
                Modifier.size(40.dp),
                tint = if (isSystemInDarkTheme()) Color.Gray else Color.DarkGray.copy(alpha = 0.5f)
            )
            Spacer(Modifier.padding(top = 5.dp))
            Text(
                text = "$drawCount draw",
                color = if (isSystemInDarkTheme()) Color.Gray else Color.DarkGray.copy(alpha = 0.5f),
                fontSize = 20.sp,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold
            )

            PlayerType(currentPlayer)

            Spacer(Modifier.padding(top = 20.dp))
        }
    }
}


@Composable
fun RestartGameLandscape(onReset: () -> Unit) {
    Button(
        {
            onReset()
        }, Modifier.width(300.dp)
    ) {
        Text(text = "Restart", fontSize = 20.sp)
    }
}

@Composable
fun GameBoardLandscape(board: List<Player?>, onCellClick: (Int) -> Unit) {
    Surface(
        Modifier.padding(bottom = 20.dp, top = 15.dp, end = 20.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (isSystemInDarkTheme()) Color(0xFF36343B) else Color(0xFFE3DCE8),
        border = if (isSystemInDarkTheme()) BorderStroke(
            1.dp, color = Color(0xFF36343B)
        ) else BorderStroke(1.dp, color = Color(0xFFE3DCE8))
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.aspectRatio(1f),
            contentPadding = PaddingValues(20.dp),
            userScrollEnabled = false
        ) {
            items(9) { pos ->
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .padding(5.dp)
                        .shadow(elevation = 8.dp, shape = RoundedCornerShape(20.dp))
                        .background(
                            MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp)
                        )
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(30.dp)
                        )
                        .clickable { onCellClick(pos) }, contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = board[pos]?.name ?: "",
                        fontSize = 30.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

            }
        }
    }

}

enum class Player {
    X, O;

    fun nextPlayer(): Player = if (this == X) O else X
}

data class GameState(
    val board: List<String> = List(9) { "" },
    val currentPlayer: String = "X",
    val stats: GameStat = GameStat(),
    val gamePhase: String = "PLAYING",
    val winner: String = ""
)

data class GameStat(
    @get:PropertyName("x_wins") val x_wins: Long = 0L,
    @get:PropertyName("o_wins") val o_wins: Long = 0L,
    @get:PropertyName("draws") val draws: Long = 0L
)

enum class GamePhase {
    PLAYING, WON, DRAW
}


class TicTacToeMachine(initialState: TicTacToeState = TicTacToeState.initialState()) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<TicTacToeState> = _state.asStateFlow()


    private fun updateGameState(stateUpdater: (TicTacToeState) -> TicTacToeState?) {
        stateUpdater(_state.value)?.let { _state.value = it }

    }

    fun makeMove(position: Int) = updateGameState { currentGameState ->

        val currentPlayer = currentGameState.currentPlayer ?: return@updateGameState null

        Log.d("Main_Activity", "TIC_TAC_TOE my player: $currentPlayer")
        if (position !in 0..8) return@updateGameState null

        if (currentGameState.cells[position] != null) return@updateGameState null

        val latestBoard =
            currentGameState.cells.toMutableList().also { it[position] = currentPlayer }.toList()

        Log.d("Main_Activity", "TIC_TAC_TOE latest board: $latestBoard")

        val latestPhase = gamePhase(latestBoard)

        Log.d("Main_Activity", "TIC_TAC_TOE latest phase: $latestPhase")

        val latestStats = when (latestPhase) {
            GamePhase.PLAYING -> currentGameState.gameStat

            GamePhase.WON -> when (checkNotNull(checkWinner(latestBoard))) {
                Player.X -> currentGameState.gameStat.copy(
                    x_wins = currentGameState.gameStat.x_wins + 1
                )

                Player.O -> currentGameState.gameStat.copy(
                    o_wins = currentGameState.gameStat.o_wins + 1
                )
            }

            GamePhase.DRAW -> currentGameState.gameStat.copy(
                draws = currentGameState.gameStat.draws + 1
            )
        }

        Log.d("Main_Activity", "TIC_TAC_TOE latest stats: $latestStats")

        TicTacToeState.getValidTicTacToeState(
            cells = latestBoard,
            currentPlayer = if (latestPhase == GamePhase.PLAYING) currentPlayer.nextPlayer() else null,
            gameStat = latestStats
        ).also { updatedState ->
            Log.d(
                "Main_Activity",
                "TIC_TAC_TOE updated state: cells=${updatedState?.cells}, currentPlayer=${updatedState?.currentPlayer}, gamePhase=${updatedState?.gamePhase}, winner=${updatedState?.winner},stats = ${updatedState?.gameStat}"
            )
        }

    }


    fun reset() = updateGameState { board ->

        TicTacToeState.getValidTicTacToeState(
            cells = List(9) { null }, currentPlayer = Player.X, gameStat = board.gameStat
        )

    }

//    fun updateStateMachineFromFirebase(remoteUiState: TicTacToeUiState) {
//        _state.value = remoteUiState
//    }

    companion object {
        val Saver: Saver<TicTacToeMachine, Any> = listSaver(save = { machine ->
            val uiState = machine.state.value
            listOf(
                uiState.cells.map { it?.name },
                uiState.currentPlayer?.name,
                uiState.gameStat.x_wins,
                uiState.gameStat.o_wins,
                uiState.gameStat.draws
            )
        }, restore = { list ->
            @Suppress("UNCHECKED_CAST") val cells = (list[0] as List<*>).map { name ->
                if (name == null) null else Player.valueOf(name as String)
            }
            val currentPlayer = (list[1] as String?)?.let { Player.valueOf(it) }
            val xWins = list[2] as Long
            val oWins = list[3] as Long
            val draws = list[4] as Long

            val restoredUiState = TicTacToeState.getValidTicTacToeState(
                cells = cells,
                currentPlayer = currentPlayer,
                gameStat = GameStat(xWins, oWins, draws)
            )!!
            TicTacToeMachine(restoredUiState)
        })
    }
}