import re

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'r') as f:
    content = f.read()

# Add observation of apiErrorMessage
if "val apiErrorMessage by mainViewModel.apiErrorMessage.collectAsState()" not in content:
    content = content.replace(
        "val isDestinationReached by mainViewModel.isDestinationReached.collectAsState()",
        "val isDestinationReached by mainViewModel.isDestinationReached.collectAsState()\n    val apiErrorMessage by mainViewModel.apiErrorMessage.collectAsState()"
    )

    toast_effect = """
    LaunchedEffect(apiErrorMessage) {
        apiErrorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            mainViewModel.clearApiError()
        }
    }
    """
    
    content = content.replace(
        "val context = LocalContext.current",
        "val context = LocalContext.current" + toast_effect
    )

with open('app/src/main/java/com/example/ui/screens/SafeRouteScreen.kt', 'w') as f:
    f.write(content)
