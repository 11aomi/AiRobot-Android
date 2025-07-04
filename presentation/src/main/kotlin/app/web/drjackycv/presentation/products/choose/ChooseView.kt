package app.web.drjackycv.presentation.products.choose

import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.constraintlayout.compose.ConstraintLayout
import app.web.drjackycv.presentation.base.view.ChooseArrowAnimation
import coil.annotation.ExperimentalCoilApi
import java.io.Serializable
import androidx.compose.material3.MaterialTheme

@ExperimentalCoilApi
@ExperimentalComposeUiApi
@ExperimentalAnimationGraphicsApi
@Composable
fun ChooseRoute(
    themeFAB: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigateToProductsList: (ChoosePathType) -> Unit,
    navigateToBle: () -> Unit = {}
) {
    ChooseView(
        themeFAB = themeFAB,
        modifier = modifier,
        navigateToProductsList = navigateToProductsList,
        navigateToBle = navigateToBle
    )
}

@Composable
fun ChooseView(
    themeFAB: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigateToProductsList: (ChoosePathType) -> Unit,
    navigateToBle: () -> Unit = {}
) {
    Scaffold(
        floatingActionButton = themeFAB,
        content = { padding ->
            ConstraintLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                val (chooseAnimation, rxButton, coroutineButton, bleButton) = createRefs()

                ChooseArrowAnimation(
                    modifier = Modifier
                        .constrainAs(chooseAnimation) {
                            start.linkTo(parent.start, margin = 20.dp)
                            end.linkTo(parent.end, margin = 20.dp)
                            bottom.linkTo(rxButton.top, margin = 20.dp)
                        }
                )
                Button(
                    modifier = Modifier
                        .requiredWidth(100.dp)
                        .constrainAs(rxButton) {
                            start.linkTo(parent.start, margin = 20.dp)
                            end.linkTo(coroutineButton.start, margin = 10.dp)
                            top.linkTo(parent.top)
                            bottom.linkTo(bleButton.top, margin = 10.dp)
                        },
                    onClick = { navigateToProductsList(ChoosePathType.RX) }
                ) {
                    Text(
                        text = "RxJava hello",
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Button(
                    modifier = Modifier
                        .requiredWidth(100.dp)
                        .constrainAs(coroutineButton) {
                            start.linkTo(rxButton.end, margin = 10.dp)
                            end.linkTo(parent.end, margin = 20.dp)
                            top.linkTo(parent.top)
                            bottom.linkTo(bleButton.top, margin = 10.dp)
                        },
                    onClick = { navigateToProductsList(ChoosePathType.COROUTINE) }
                ) {
                    Text(
                        text = "Coroutines",
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Button(
                    modifier = Modifier
                        .requiredWidth(220.dp)
                        .constrainAs(bleButton) {
                            start.linkTo(parent.start, margin = 20.dp)
                            end.linkTo(parent.end, margin = 20.dp)
                            top.linkTo(rxButton.bottom, margin = 10.dp)
                            bottom.linkTo(parent.bottom)
                        },
                    onClick = { navigateToBle() }
                ) {
                    Text(
                        text = "蓝牙设备管理",
                        modifier = Modifier.padding(4.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        modifier = modifier
    )
}

@Composable //TODO
fun PathButton(
    name: String,
    modifier: Modifier = Modifier/*, selectedPath: (ChoosePathType) -> Unit*/
) {
    Button(
        onClick = {

        },
        modifier = modifier
    ) {
        Text(
            text = name,
            modifier = Modifier.padding(4.dp),
            style = TextStyle(fontSize = 11.sp)
        )
    }
}

enum class CirclePosition {
    Start, Finish
}

enum class ChoosePathType : Serializable {
    COROUTINE,
    RX
}

@ExperimentalCoilApi
@ExperimentalComposeUiApi
@ExperimentalAnimationGraphicsApi
@Preview
@Composable
private fun ChooseViewPreview() {
    ChooseView(
        themeFAB = {}, 
        modifier = Modifier, 
        navigateToProductsList = { _ -> },
        navigateToBle = {}
    )
}