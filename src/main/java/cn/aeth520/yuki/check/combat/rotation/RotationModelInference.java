package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.combat.rotation.model.FeatureExtractor;
import cn.aeth520.yuki.check.combat.rotation.model.FeatureNormalizer;
import cn.aeth520.yuki.check.combat.rotation.model.InferenceEngine;
import cn.aeth520.yuki.check.combat.rotation.model.LogisticRegressionModel;
import cn.aeth520.yuki.check.combat.rotation.model.ModelConfig;
import cn.aeth520.yuki.check.combat.rotation.model.ModelLoader;
import cn.aeth520.yuki.check.combat.rotation.model.ProbabilityAggregator;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.check.util.processor.rotateprocessor.RotateProcessor;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;

/**
 * Rotation sequence that a fitted human-input model rejects.
 */
@CheckData(
        name = "RotationModelInference",
        type = CheckType.ANALYSIS,
        configName = "RotationModelInference",
        description = "Rotation sequence that a fitted human-input model rejects",
        decay = 0.90,
        experimental = true
)
public final class RotationModelInference extends Check implements RotationCheck {
    private ModelConfig config;
    private FeatureExtractor extractor;
    private FeatureNormalizer normalizer;
    private LogisticRegressionModel model;
    private InferenceEngine engine;
    private ProbabilityAggregator aggregator;

    public RotationModelInference(PlayerSession player) {
        super(player);
        rebuildPipeline();
    }

    private void rebuildPipeline() {
        config = ModelConfig.from(this);
        extractor = new FeatureExtractor();
        normalizer = new FeatureNormalizer(8, config.getNormalizationWindow());
        model = ModelLoader.loadRotationModel();
        engine = new InferenceEngine(extractor, normalizer, model);
        aggregator = new ProbabilityAggregator(config.getProbabilityWindow());
    }

    @Override
    public void process(RotationUpdate up) {
        if (player.getDeltaXZ() < 0.02 || !player.hasAttackedSince(650L)
                || hasExemptions() || !shouldModifyPackets()) {
            buffer *= 0.80;
            return;
        }

        final int sens = player.calculateSensitivity();
        final int sensTemp = player.getRotateProcessor().totalSensitivityClient;
        if (sens < 50 || sens > 150 || sensTemp < 60 || sensTemp >= 150) {
            buffer *= 0.95;
            return;
        }

        if (player.getTarget() == null
                || player.getTarget().getType() != EntityTypes.PLAYER) {
            return;
        }

        // The range must cover the 2-4 block distances of normal PvP. A 0.85 block limit would only
        // admit point-blank hits, so the ML check would almost never run.
        if (player.getTarget().getPossibleCollisionBoxes().distance(player.boundingBox) > 4.0) {
            return;
        }

        RotateProcessor rp = up.getProcessor();

        InferenceEngine.InferenceResult result = engine.infer(rp);

        if (engine.sampleCount() < config.getMinSamples()) return;

        aggregator.add(result.probability());

        if (!aggregator.hasEnoughSamples(config.getMinProbabilitySamples())) return;

        aggregator.aggregate();

        double inc = aggregator.computeIncrement(config, result.probability());

        if (inc > 0) {
            buffer = buffer * config.getBufferDecay() + Math.min(config.getMaxIncrement(), inc);
        } else {
            buffer *= config.getBufferDecay();
        }

        if (buffer > config.getFlagThreshold()
                && reportViolation(buildDebug(result))) {
            buffer *= config.getPostFlagDecay();
        }
    }

    private String buildDebug(InferenceEngine.InferenceResult result) {
        return String.format(
                "p= %.3f\nmean= %.3f\npeak= %.3f\nlogit= %.2f\nbuf= %.2f",
                result.probability(),
                aggregator.getLastMean(),
                aggregator.getLastPeak(),
                result.logit(),
                buffer
        );
    }

    private boolean hasExemptions() {
        return isExempt(ExemptType.TELEPORT, ExemptType.SERVER_SENT_PULLBACK, ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING, ExemptType.VEHICLE)
                || player.packetState.horseInteractCausedForcedRotation;
    }

    @Override
    public void reload() {
        super.reload();
        rebuildPipeline();
        buffer = 0;
    }
}
