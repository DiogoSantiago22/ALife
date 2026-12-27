# ALife — Regras do Projeto

## Stack e Idioma
- Java 21 (JDK 21), interface em Java Swing, pacote raiz `com.diogo`.
- Nomes de classes, métodos e variáveis em inglês; comentários breves e respostas em português de Portugal (PT-PT).

## Estrutura Principal
- `com.diogo.engine`: `SimulationEngine`
- `com.diogo.entity` / `entity.sensor`: `Creature`, `Herbivore`, `Carnivore`, `Diet`, `Plant`, `SensorHit`, `SensorReading`
- `com.diogo.genetics`: `Genome`, `NeuralNetwork`
- `com.diogo.world`: `SpatialGrid`, `World` (próximos: `BiomeType`, `TerrainMap`)
- `com.diogo.telemetry`: `ConsoleTelemetry`
- `com.diogo.ui`: `SimulationFrame`, `SimulationHistory`, `WorldCanvas`

## Regras de Performance (Zero-Allocation)
- Nos caminhos quentes (`World.tick()`, `handleNeuralSensing()`, `handleFeeding()`, `handleReproduction()`, `Creature.senseClosest()`, `NeuralNetwork.feedForward()` e `SpatialGrid`), é proibido usar Java Streams (`stream()`), lambdas que capturem variáveis ou criar objetos temporários (`new ArrayList<>()`, vetores ou `Optional`).
- Reutiliza sempre os buffers e acumuladores primitivos existentes na classe.

## Invariantes Arquiteturais
- A fonte única de verdade para o número de inputs da rede neuronal são as constantes em `Genome` (`HERBIVORE_INPUTS`, `CARNIVORE_INPUTS`). Mantém `World` e `Genome` sempre sincronizados e o `bias = 1.0` sempre no último índice.
- O mundo é toroidal: qualquer nova lógica de distância, colisão, spawn ou sensor tem de aplicar wrap-around sobre `width` e `height` e evitar `NaN` / divisão por zero.
- Mantém `cellSize` da `SpatialGrid` alinhado com `World` e `WorldCanvas` (nunca hardcode na UI).

## Regras de Edição e Equilíbrio
- Faz apenas alterações mínimas e cirúrgicas nos ficheiros pedidos.
- Não alteres constantes de equilíbrio já afinadas localmente (ex.: `DIGESTION_RATE`, `SATIETY_THRESHOLD_RATIO`, `MAX_STOMACH_CAPACITY`, custos metabólicos ou parâmetros de `World` em `Main.java`) sem perguntar primeiro.
- Antes de concluir qualquer alteração, verifica se o projeto compila e resume o que foi alterado em cada ficheiro.
- Trabalhamos por branches curtas (`feat/...`). Nunca corras `git commit`, `git merge` ou `git push` sem pedido explícito.