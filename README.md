# Missão de inspeção com o drone Tello

Atividade prática final de Programação Orientada a Objetos.

**Autor:** David Lucas Reis Lima

Aplicação Java que monta uma missão de inspeção retangular, valida os movimentos, executa o percurso e grava um relatório. A mesma missão roda em dois modos: **simulado** e **Tello real**. O modo é escolhido uma única vez, no início do programa.

Para ensaiar e gravar o vídeo sem o drone, o projeto também traz o **Tello Virtual** (pasta `simulador/`): uma janela que recebe os mesmos comandos UDP do drone real e mostra o voo na tela (seção 4.1).

![Tello Virtual executando a missão 100 x 60 cm](docs/tello_virtual_previa.gif)

---

## 1. Requisitos

- JDK 11 ou mais novo (`javac -version` no terminal deve mostrar 11+).
- Nenhuma biblioteca externa.
- Para o modo real: um DJI/Ryze Tello e um computador com Wi-Fi.

## 2. Como executar

### Windows
Dê dois cliques em **`executar.bat`** (ou rode no terminal, dentro da pasta do projeto).

### Linux / macOS
```sh
./executar.sh
```

### Pela IDE (IntelliJ, NetBeans, Eclipse, VS Code)
Abra a pasta do projeto, marque `src` como pasta de código-fonte (e `test` também, para os testes) e execute a classe `tello.app.Main`.

### Pelo terminal, manualmente
```sh
javac -encoding UTF-8 -d out -sourcepath src src/tello/app/Main.java
java -cp out tello.app.Main
```

## 3. Modo simulado

1. Escolha `1 - Simulado`.
2. Informe a bateria inicial (Enter = 80%).
3. Opcional: informe qual avanço deve ficar sem resposta (1 a 4) para demonstrar a falha. Enter = nenhum.
4. Informe comprimento e largura em cm. Se alguma medida estiver fora de 20 a 500 cm, o programa diz **qual** corrigir e pergunta só ela de novo.
5. Confira o plano e confirme com `s`.

Cada etapa aparece na tela enquanto acontece, e o relatório é salvo em `relatorios/missao_AAAAMMDD_HHMMSS.csv`.

## 4. Modo Tello real

> Faça a demonstração em área livre, sob supervisão, **depois** de validar o mesmo percurso no simulador.

1. Ligue o Tello e posicione-o na marca de origem, com a frente voltada para o primeiro lado do retângulo.
2. Conecte o computador à rede Wi-Fi **`TELLO-XXXXXX`** do drone (desconecte VPN e cabo de rede, se houver).
3. **Windows:** na primeira execução, o Firewall pergunta se o Java pode usar a rede. Marque **redes privadas e públicas** e permita. Sem isso, as respostas do drone são bloqueadas e todo comando termina em "sem resposta".
4. Execute o programa e escolha `2 - Tello real`.
5. Informe as dimensões definidas pelo professor e confirme com `s`.
6. A partir da confirmação não há mais nenhuma entrada de teclado: o Tello pousa sozinho após 15 s sem comandos.

O limite de tamanho para o voo real fica em `Main.LIMITE_VOO_REAL_CM` (hoje 500 cm, o máximo do SDK). Ajuste para o espaço definido pelo professor.

### 4.1 Tello Virtual (ensaio sem o drone)

O Tello Virtual é um drone de mentira que roda no próprio computador. Ele escuta UDP em `127.0.0.1:8889`, responde como o Tello (`ok`, `error`, valor da bateria), só confirma cada movimento quando ele termina e pousa sozinho após 15 s sem comandos. A missão fala com ele usando **a mesma classe `DroneTello`** do voo real; só o endereço muda.

1. Abra **`abrir_tello_virtual.bat`** (Linux/macOS: `./abrir_tello_virtual.sh`). Deixe a janela aberta.
2. Abra **`executar.bat`** e escolha `3 - Tello virtual`.
3. Informe as medidas e confirme. O drone voa o retângulo na janela, e o painel de baixo mostra cada comando recebido (`<-`) e cada resposta enviada (`->`).

No painel da direita dá para preparar os cenários de teste antes de cada voo:

| Cenário | Como preparar no Tello Virtual |
|---|---|
| Missão válida | Bateria 80, falha "Nenhuma", clicar em **Reiniciar** |
| Limite de bateria | Bateria 29 (depois 30), clicar em **Reiniciar** |
| Falha durante o voo | Falha "forward sem resposta (comando perdido)", forward nº 2, clicar em **Reiniciar** |
| Drone se moveu sem confirmar | Falha "forward sem resposta (executa e não confirma)", forward nº 2 |
| Pouso sem resposta | Falha "land sem resposta": a missão registra o pouso não confirmado e o drone pousa sozinho 15 s depois |

O cenário de distância inválida não precisa do drone: basta digitar 10 cm em uma das medidas.

### Comunicação com o SDK

O computador envia texto por UDP para `192.168.10.1`, porta `8889`, e espera a resposta de cada comando antes de enviar o próximo.

| Operação Java      | Comando do SDK | Resposta esperada |
|--------------------|----------------|-------------------|
| `conectar()`       | `command`      | `ok`              |
| `consultarBateria()` | `battery?`   | número de 0 a 100 |
| `decolar()`        | `takeoff`      | `ok`              |
| `avancar(60)`      | `forward 60`   | `ok`              |
| `girarDireita(90)` | `cw 90`        | `ok`              |
| `pousar()`         | `land`         | `ok`              |

- Tempo limite de 10 s por comando (menor que os 15 s do pouso automático, para ainda dar tempo de mandar o `land`).
- `command` é tentado até 3 vezes, porque não move o drone. Comandos de movimento **nunca** são reenviados.
- Antes de cada envio, respostas atrasadas que ficaram no socket são descartadas, para não serem confundidas com a resposta do comando novo.
- Qualquer resposta diferente de `ok` (ex.: `error`, `error Motor stop`) vira `ComandoRecusadoException`.

O Tello comum usa o SDK 1.3. Os comandos usados aqui são os mesmos no Tello SDK 2.0 User Guide.

## 5. Testes

### Windows
Dê dois cliques em **`testar.bat`**.

### Linux / macOS
```sh
./testar.sh
```

São dois programas de teste (sem JUnit, rodam em qualquer JDK):

**`TestesAceitacao`**: os quatro cenários do enunciado no simulador. Cada um grava seu relatório em `relatorios/testes/`.

| Cenário | O que é verificado | Relatório |
|---|---|---|
| 1. Missão válida | Bateria 80%, 100 x 60 cm: percorre 320 cm, volta a (0, 0) com orientação 0° e termina no solo | `cenario1_missao_valida.csv` |
| 2. Distância inválida | Um lado de 10 cm: o programa diz se é o comprimento ou a largura e nenhum comando chega ao drone | `cenario2_distancia_invalida.csv` |
| 3. Limite de bateria | 29%: missão recusada com o motivo no relatório. 30%: missão autorizada e concluída | `cenario3a_bateria_29.csv`, `cenario3b_bateria_30.csv` |
| 4. Falha durante o voo | 2º avanço sem resposta: registrado como NÃO CONFIRMADO, não é repetido, o percurso para, o drone tenta pousar e o relatório diz se o pouso foi confirmado | `cenario4a_...`, `cenario4b_...`, `cenario4c_...` |

O cenário 4 aparece em três variações:
- **4a**: o drone perdeu o comando (não se moveu).
- **4b**: o drone se moveu, mas a confirmação se perdeu. O relatório é idêntico ao de 4a, mas o drone voou 60 cm a mais. Isso mostra por que o avanço não pode ser repetido automaticamente.
- **4c**: o pouso de segurança também fica sem resposta, e o relatório registra "pouso NÃO confirmado".

**`TesteIntegracaoUdp`**: testa a classe `DroneTello` de verdade, por UDP, contra um "Tello falso" (`TelloFalso`) que roda em `127.0.0.1`. Comprova o envio dos comandos na ordem, a leitura da bateria, o tratamento de `error`, o tempo limite e o descarte de respostas atrasadas. Serve para ensaiar a integração sem o drone.

## 6. Modelagem orientada a objetos

```mermaid
classDiagram
    direction TB
    class Drone {
        <<interface>>
        +conectar()
        +consultarBateria() int
        +decolar()
        +avancar(int cm)
        +girarDireita(int graus)
        +pousar()
        +resumoEstado() String
    }
    class DroneTello {
        -DatagramSocket socket
        -int timeoutMs
        -enviar(String comando) String
    }
    class DroneSimulado {
        -double x
        -double y
        -int orientacao
        -int bateria
        -boolean emVoo
        +simularSemResposta(comando, ocorrencia, falha)
    }
    class AcaoDeVoo {
        <<abstract>>
        +executar(Drone drone)*
        +getParametro() String
        +getDistanciaCm() int
    }
    class Missao {
        -List~AcaoDeVoo~ acoes
        +executar(Drone, RelatorioMissao) StatusMissao
        +descreverPlano() String
    }
    class PlanejadorMissao {
        +planejarRetangulo(comprimento, largura) Missao
    }
    class RelatorioMissao {
        -List~RegistroMissao~ registros
        +registrar(acao, parametro, resultado, detalhe)
        +salvarCsv(Path)
    }
    Drone <|.. DroneTello
    Drone <|.. DroneSimulado
    AcaoDeVoo <|-- Decolar
    AcaoDeVoo <|-- Avancar
    AcaoDeVoo <|-- GirarDireita
    AcaoDeVoo <|-- Pousar
    Missao *-- "1..*" AcaoDeVoo
    PlanejadorMissao ..> Missao : cria
    Missao ..> Drone : usa
    Missao ..> RelatorioMissao : registra
    RelatorioMissao *-- "*" RegistroMissao
```

Hierarquia de exceções:

```mermaid
classDiagram
    Exception <|-- DroneException
    DroneException <|-- ComunicacaoException
    ComunicacaoException <|-- SemRespostaException
    DroneException <|-- ComandoRecusadoException
    Exception <|-- PercursoInvalidoException
    IllegalArgumentException <|-- ParametroInvalidoException
```

### Quem sabe o quê

| Pergunta do enunciado | Resposta no projeto |
|---|---|
| Qual objeto conhece o percurso? | `Missao` (lista ordenada de ações), montada pelo `PlanejadorMissao` |
| Qual sabe executar cada movimento? | Cada subclasse de `AcaoDeVoo` (`Decolar`, `Avancar`, `GirarDireita`, `Pousar`) |
| Qual sabe conversar com o drone? | As implementações de `Drone`: `DroneTello` (UDP) e `DroneSimulado` |

### Organização das pastas

```
src/tello/
  app/        Main                      leitura do teclado e escolha do modo
  drone/      Drone, DroneTello, DroneSimulado, LimitesSdk
  acoes/      AcaoDeVoo, Decolar, Avancar, GirarDireita, Pousar
  missao/     Missao, PlanejadorMissao, StatusMissao
  relatorio/  RelatorioMissao, RegistroMissao, ResultadoRegistro
  excecoes/   DroneException e subclasses, PercursoInvalidoException, ParametroInvalidoException
test/tello/testes/
  TestesAceitacao, TesteIntegracaoUdp, TelloFalso
simulador/tello/virtual/
  TelloVirtual, MotorTelloVirtual, PainelVoo   drone virtual com janela (não faz parte da avaliação)
relatorios/testes/   relatórios CSV gerados pelos testes
```

## 7. Onde cada critério de avaliação aparece

| Critério | Onde ver |
|---|---|
| **Modelagem e encapsulamento** | Atributos `private`; `Missao` guarda uma cópia imutável da lista; `Avancar` e `GirarDireita` validam o parâmetro no construtor (`LimitesSdk`); `DroneSimulado` só expõe getters de leitura; `RelatorioMissao` devolve lista somente leitura |
| **Herança, interfaces e polimorfismo** | `AcaoDeVoo` abstrata com 4 subclasses; interface `Drone` com 2 implementações; `Missao` chama só `acao.executar(drone)`; a única escolha de tipo de drone está no início de `Main`; `getDistanciaCm()` e `exigePousoDeSegurancaSeFalhar()` são sobrescritos em vez de usar `instanceof` |
| **Execução da missão** | `PlanejadorMissao.planejarRetangulo` monta as 10 ações a partir das medidas; o cenário 1 comprova 320 cm e retorno a (0, 0) e 0° |
| **Integração com o SDK** | `DroneTello`: `command`, `DatagramSocket`/`DatagramPacket`, espera de resposta, leitura de `battery?`, tratamento de `error`; comprovado por `TesteIntegracaoUdp` |
| **Exceções, testes e relatório** | Hierarquia `DroneException`; `SemRespostaException` modela o caso "não sei se o drone se moveu"; 4 cenários em `TestesAceitacao`; relatórios CSV em `relatorios/testes/` |

## 8. Decisão de projeto: comando sem resposta

Quando um `forward` fica sem resposta, há duas possibilidades: o drone perdeu o comando, ou executou o movimento e a confirmação se perdeu. O programa não tem como saber qual aconteceu. Por isso:

1. a ação é registrada como **NÃO CONFIRMADA** (e não como erro ou sucesso);
2. o comando **não é repetido** (repetir poderia fazer o drone voar o dobro);
3. o percurso é interrompido e as ações restantes aparecem como **CANCELADAS**;
4. o programa tenta **um** pouso de segurança e registra se ele foi confirmado.

## 9. Roteiro sugerido para o vídeo

1. Mostrar o diagrama de classes e explicar "quem sabe o quê" (seção 6).
2. Abrir `Missao.executar` e mostrar a linha `acao.executar(drone)`.
3. Mostrar o único `if` de escolha do drone em `Main`.
4. Rodar `testar.bat` e comentar os quatro cenários; abrir um CSV no Excel.
5. Rodar `executar.bat` no modo simulado com 100 x 60 cm.
6. Abrir o Tello Virtual ao lado e rodar o modo 3: mostrar o drone voando e o log de comandos UDP. Repetir com a falha no 2º forward.
7. Mostrar o voo real, se houver.
