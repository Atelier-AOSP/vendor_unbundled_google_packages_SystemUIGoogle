/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot

import android.app.appfunctions.AppFunctionException
import android.app.appfunctions.AppFunctionManager
import android.app.appfunctions.AppFunctionMetadata
import android.app.appfunctions.AppFunctionName
import android.app.appfunctions.AppFunctionSearchSpec
import android.app.appfunctions.AppFunctionState
import android.app.appfunctions.ExecuteAppFunctionRequest
import android.app.appfunctions.ExecuteAppFunctionResponse
import android.app.appsearch.GenericDocument
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import android.os.UserHandle
import android.util.Log
import androidx.appcompat.content.res.AppCompatResources
import com.android.internal.app.AssistUtils
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.screenshot.ui.viewmodel.ActionButtonAppearance
import com.android.systemui.util.time.SystemClock
import com.google.android.energyeffects.EffectState
import com.google.android.energyeffects.EnergyShaderConfig
import com.google.android.energyeffects.builder.DefaultChipConfig
import com.google.android.energyeffects.colors.EnergyColors
import com.google.android.energyeffects.view.EnergyShaderDrawable
import com.google.android.systemui.button.AnimatedActionBackgroundGoogle
import com.google.android.systemui.res.R
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Finds and runs the Google app's "remember this" app function for the screenshot Remember chip.
 */
class RememberController
@Inject
constructor(
    private val context: Context,
    private val appFunctionManager: AppFunctionManager,
    private val assistUtils: AssistUtils,
    @Background private val executor: Executor,
    private val clock: SystemClock,
) {
    private var rememberFunctionName: AppFunctionName? = null

    /**
     * Whether the chip can be shown: the screenshot belongs to this user, the Google app is the
     * active assistant and its remember function is enabled.
     */
    suspend fun isRememberEnabled(userHandle: UserHandle): Boolean =
        suspendCancellableCoroutine { continuation ->
            if (userHandle != context.user) {
                Log.d(
                    TAG,
                    "Remember disabled: screenshot userHandle ($userHandle) does not match " +
                        "context.user (${context.user})",
                )
                continuation.resume(false)
                return@suspendCancellableCoroutine
            }
            val activeAssistant = assistUtils.activeServiceComponentName?.packageName
            if (activeAssistant != GOOGLE_APP_PACKAGE) {
                Log.d(
                    TAG,
                    "Remember disabled: active assistant ($activeAssistant) is not " +
                        GOOGLE_APP_PACKAGE,
                )
                continuation.resume(false)
                return@suspendCancellableCoroutine
            }
            appFunctionManager.searchAppFunctions(
                REMEMBER_SEARCH_SPEC,
                executor,
                SearchRememberFunctionOutcomeReceiver(continuation) { functionName ->
                    rememberFunctionName = functionName
                    appFunctionManager.getAppFunctionStates(
                        listOf(functionName),
                        executor,
                        AppFunctionStatesOutcomeReceiver(continuation),
                    )
                },
            )
        }

    // ??? Stock inlined this into ScreenshotActionsProviderGoogle; the name is lost.
    fun getRememberButtonAppearance() =
        ActionButtonAppearance(
            AppCompatResources.getDrawable(context, R.drawable.ic_bookmark_spark),
            context.resources.getString(R.string.screenshot_remember_label),
            context.resources.getString(R.string.screenshot_remember_description),
            customBackground =
                AnimatedActionBackgroundGoogle(
                    context,
                    clock,
                    shaderDrawable = getCustomShaderDrawable(),
                ),
        )

    /** Sends the screenshot to the remember function. Returns whether it ran. */
    // ??? Stock inlined this into ScreenshotActionsProviderGoogle; the name is lost.
    suspend fun executeRemember(uri: Uri): Boolean = suspendCancellableCoroutine { continuation ->
        val functionName = rememberFunctionName
        if (functionName == null) {
            if (continuation.isActive) {
                continuation.resume(false)
            }
            return@suspendCancellableCoroutine
        }
        val request =
            ExecuteAppFunctionRequest.Builder(functionName)
                .setParameters(
                    GenericDocument.Builder<GenericDocument.Builder<*>>("", "", "")
                        .setPropertyDocument(
                            "rememberThisParams",
                            GenericDocument.Builder<GenericDocument.Builder<*>>("", "", "")
                                .setPropertyString("callingPackageName", context.packageName)
                                .setPropertyString("callingPackageVersion", "")
                                .setPropertyString("textQuery", "remember this")
                                .setPropertyBoolean("autoSubmit", true)
                                .setPropertyDocument(
                                    "attachments",
                                    GenericDocument.Builder<GenericDocument.Builder<*>>("", "", "")
                                        .setPropertyString("uri", uri.toString())
                                        .setPropertyString("displayName", "screenshot.png")
                                        .setPropertyString("mimeType", "image/png")
                                        .build(),
                                )
                                .build(),
                        )
                        .build()
                )
                .build()
        context.grantUriPermission(GOOGLE_APP_PACKAGE, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        appFunctionManager.executeAppFunction(
            request,
            executor,
            CancellationSignal(),
            ExecuteRememberOutcomeReceiver(continuation),
        )
    }

    private fun getCustomShaderDrawable(): EnergyShaderDrawable {
        val color = context.getColor(com.android.internal.R.color.materialColorSecondary)
        val chipConfig =
            object :
                DefaultChipConfig(
                    color,
                    EnergyColors.of(com.android.internal.R.color.materialColorSecondary, context),
                    color,
                ) {
                override fun chipEntryConfig(): EnergyShaderConfig {
                    val config = super.chipEntryConfig()
                    return config.copy(layout = config.layout.copy(spread = 0f))
                }
            }
        lateinit var drawable: EnergyShaderDrawable
        drawable =
            EnergyShaderDrawable(
                context,
                chipConfig.initialConfig(),
                chipConfig.createEffectsBuilder().buildKeyframeSequences(),
                EffectState.HIDDEN,
                { state ->
                    if (state == EffectState.ENTRY) {
                        drawable.updateState(EffectState.LOOP, false)
                    }
                },
                timeSupplierMs = { clock.currentTimeMillis() },
            )
        drawable.offsetAnchoredCenterByBounds = true
        return drawable
    }

    private class SearchRememberFunctionOutcomeReceiver(
        private val continuation: CancellableContinuation<Boolean>,
        private val onFunctionFound: (AppFunctionName) -> Unit,
    ) : OutcomeReceiver<List<AppFunctionMetadata>, Exception> {
        override fun onResult(result: List<AppFunctionMetadata>?) {
            val functionName = result?.firstOrNull()?.name
            if (functionName != null) {
                onFunctionFound(functionName)
                return
            }
            Log.d(TAG, "Remember disabled: no remember app function found in search metadata")
            if (continuation.isActive) {
                continuation.resume(false)
            }
        }

        override fun onError(error: Exception) {
            Log.w(TAG, "Remember disabled: error searching app functions", error)
            if (continuation.isActive) {
                continuation.resume(false)
            }
        }
    }

    // ??? R8 merged this class into ExecuteRememberOutcomeReceiver; its name is lost.
    private class AppFunctionStatesOutcomeReceiver(
        private val continuation: CancellableContinuation<Boolean>
    ) : OutcomeReceiver<List<AppFunctionState>, Exception> {
        override fun onResult(result: List<AppFunctionState>?) {
            val state = result?.firstOrNull()
            val enabled = state != null && state.isEnabled
            if (!enabled) {
                if (state == null) {
                    Log.d(TAG, "Remember disabled: app function states list is null or empty")
                } else {
                    Log.d(TAG, "Remember disabled: app function state is not enabled ($state)")
                }
            }
            if (continuation.isActive) {
                continuation.resume(enabled)
            }
        }

        override fun onError(error: Exception) {
            Log.w(TAG, "Remember disabled: error getting app function states", error)
            if (continuation.isActive) {
                continuation.resume(false)
            }
        }
    }

    private class ExecuteRememberOutcomeReceiver(
        private val continuation: CancellableContinuation<Boolean>
    ) : OutcomeReceiver<ExecuteAppFunctionResponse, AppFunctionException> {
        override fun onResult(result: ExecuteAppFunctionResponse) {
            Log.d(TAG, "App function executed successfully: $result")
            if (continuation.isActive) {
                continuation.resume(true)
            }
        }

        override fun onError(error: AppFunctionException) {
            Log.e(TAG, "Error executing app function", error)
            if (continuation.isActive) {
                continuation.resume(false)
            }
        }
    }

    private companion object {
        const val TAG = "RememberController"
        const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

        val REMEMBER_SEARCH_SPEC: AppFunctionSearchSpec =
            AppFunctionSearchSpec.Builder()
                .setPackageNames(setOf(GOOGLE_APP_PACKAGE))
                .setSchemaCategory("remember_this")
                .setSchemaName("invokeRememberThis")
                .build()
    }
}
