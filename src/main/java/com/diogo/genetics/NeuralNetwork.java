package com.diogo.genetics;

import java.util.Random;

public class NeuralNetwork {
    private final int inputSize;
    private final int hiddenSize;
    private final int outputSize;

    private final double[] weightsIH;
    private final double[] weightsHO;

    // Buffers reutilizáveis por criatura (Zero-Allocation durante o tick)
    private final double[] inputs;
    private final double[] hidden;
    private final double[] outputs;

    public NeuralNetwork(int inputSize, int hiddenSize, int outputSize, Random random) {
        this.inputSize = inputSize;
        this.hiddenSize = hiddenSize;
        this.outputSize = outputSize;

        this.weightsIH = new double[inputSize * hiddenSize];
        this.weightsHO = new double[(hiddenSize + 1) * outputSize];
        this.inputs = new double[inputSize];
        this.hidden = new double[hiddenSize];
        this.outputs = new double[outputSize];

        // Inicialização Xavier/Glorot leve para evitar saturação inicial do tanh
        double scaleIH = Math.sqrt(2.0 / (inputSize + hiddenSize));
        for (int i = 0; i < weightsIH.length; i++) {
            weightsIH[i] = random.nextGaussian() * scaleIH;
        }

        double scaleHO = Math.sqrt(2.0 / (hiddenSize + 1 + outputSize));
        for (int i = 0; i < weightsHO.length; i++) {
            weightsHO[i] = random.nextGaussian() * scaleHO;
        }

        // Bias positivo inicial no output 1 (acelerador) para evitar criaturas paradas na Gen 0
        if (outputSize > 1) {
            weightsHO[(hiddenSize + 1) + hiddenSize] = 0.65;
        }
    }

    private NeuralNetwork(int inputSize, int hiddenSize, int outputSize,
                          double[] weightsIH, double[] weightsHO) {
        this.inputSize = inputSize;
        this.hiddenSize = hiddenSize;
        this.outputSize = outputSize;
        this.weightsIH = weightsIH;
        this.weightsHO = weightsHO;
        this.inputs = new double[inputSize];
        this.hidden = new double[hiddenSize];
        this.outputs = new double[outputSize];
    }

    public double[] feedForward(double[] inputs) {
        if (inputs.length != inputSize) {
            throw new IllegalArgumentException(
                    "Desalinhamento na rede neuronal: esperava " + inputSize + " inputs, recebeu " + inputs.length);
        }

        System.arraycopy(inputs, 0, this.inputs, 0, inputSize);
        for (int h = 0; h < hiddenSize; h++) {
            double sum = 0.0;
            int offset = h * inputSize;
            for (int i = 0; i < inputSize; i++) {
                sum += inputs[i] * weightsIH[offset + i];
            }
            hidden[h] = Math.tanh(sum);
        }

        for (int o = 0; o < outputSize; o++) {
            int offset = o * (hiddenSize + 1);
            double sum = weightsHO[offset + hiddenSize]; // Bias da camada oculta
            for (int h = 0; h < hiddenSize; h++) {
                sum += hidden[h] * weightsHO[offset + h];
            }
            outputs[o] = Math.tanh(sum);
        }

        return outputs;
    }

    public NeuralNetwork copyAndMutate(double mutationRate, Random random) {
        double[] childIH = weightsIH.clone();
        double[] childHO = weightsHO.clone();

        mutateArray(childIH, mutationRate, random);
        mutateArray(childHO, mutationRate, random);

        return new NeuralNetwork(inputSize, hiddenSize, outputSize, childIH, childHO);
    }

    public NeuralNetwork copyAndMutate(double mutationRate, Random random, double amplitudeMultiplier) {
        if (amplitudeMultiplier == 1.0) {
            return copyAndMutate(mutationRate, random);
        }
        double[] childIH = weightsIH.clone();
        double[] childHO = weightsHO.clone();
        double scaledRate = Math.clamp(mutationRate, 0.0, 1.0);
        mutateArrayScaled(childIH, scaledRate, amplitudeMultiplier, random);
        mutateArrayScaled(childHO, scaledRate, amplitudeMultiplier, random);
        return new NeuralNetwork(inputSize, hiddenSize, outputSize, childIH, childHO);
    }

    private void mutateArray(double[] weights, double mutationRate, Random random) {
        for (int i = 0; i < weights.length; i++) {
            if (random.nextDouble() < mutationRate) {
                if (random.nextDouble() < 0.08) {
                    // Mutação de choque (8%): salto maior para descobrir novas táticas
                    weights[i] += random.nextGaussian() * 0.75;
                } else {
                    // Deriva fina (92%): ajuste gradual de reflexos existentes
                    weights[i] += random.nextGaussian() * 0.15;
                }
                weights[i] = Math.clamp(weights[i], -5.0, 5.0);
            }
        }
    }

    private void mutateArrayScaled(double[] weights, double mutationRate,
                                   double amplitudeMultiplier, Random random) {
        for (int i = 0; i < weights.length; i++) {
            if (random.nextDouble() < mutationRate) {
                if (random.nextDouble() < 0.08) {
                    weights[i] += random.nextGaussian() * 0.75 * amplitudeMultiplier;
                } else {
                    weights[i] += random.nextGaussian() * 0.15 * amplitudeMultiplier;
                }
                weights[i] = Math.clamp(weights[i], -5.0, 5.0);
            }
        }
    }

    public int getInputSize() { return inputSize; }
    public int getHiddenSize() { return hiddenSize; }
    public int getOutputSize() { return outputSize; }
    public double getInputActivation(int inputIndex) { return inputs[inputIndex]; }
    public double getHiddenActivation(int hiddenIndex) { return hidden[hiddenIndex]; }
    public double getOutputActivation(int outputIndex) { return outputs[outputIndex]; }
    public double getWeightIH(int hiddenIndex, int inputIndex) {
        return weightsIH[hiddenIndex * inputSize + inputIndex];
    }
    public double getWeightHO(int outputIndex, int hiddenIndex) {
        return weightsHO[outputIndex * (hiddenSize + 1) + hiddenIndex];
    }
    public double[] getWeightsIH() { return weightsIH; }
    public double[] getWeightsHO() { return weightsHO; }
}