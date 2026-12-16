# Decisões e desvios da especificação

Formato: data · decisão · motivo.

## Decisões da especificação (registro exigido por ela)

- **30/09/2026 · Conflito de sync: alteração local pendente vence.** O download nunca sobrescreve item com entrada no outbox, e o `PATCH` envia só os campos alterados (`changedFields`). Motivo: edições em campos diferentes no celular e no Google sobrevivem (spec 7.2).
- **30/09/2026 · Limitação conhecida de alarmes: Direct Boot fica fora do MVP.** O `BOOT_COMPLETED` só chega depois do primeiro desbloqueio após reiniciar; um alarme que cairia antes desse desbloqueio não toca. Solução futura: `LOCKED_BOOT_COMPLETED`, componentes `directBootAware` e cópia dos próximos alarmes em `createDeviceProtectedStorageContext()` (spec 7.4).

## Ambiente e versões

- **30/09/2026 · Projeto esqueleto ainda não existe (M0 bloqueado no passo 3.1).** O repositório foi clonado só com a documentação; não há `gradlew`, Android SDK nem Android Studio nesta máquina (há JDK 25 do sistema e IntelliJ IDEA). A spec manda partir do esqueleto gerado pelo Android Studio. Enquanto isso, só a documentação do M0 é preparada.
- **12/10/2026 · Esqueleto criado** no Android Studio Rabbit 1 (2026.2.1.8), Empty Activity, `com.sincronia.app`, minSdk 26. O template trouxe `compileSdk`/`targetSdk` 37.
- **12/10/2026 · Versões do M0** (`gradle/libs.versions.toml`; as do template foram mantidas, as bibliotecas desatualizadas subiram para a última estável no Google Maven / Maven Central nesta data):
  Gradle 9.6.0 · AGP 9.4.1 (Kotlin embutido) · Kotlin/plugin Compose 2.2.10 · KSP 2.3.12 · Compose BOM 2026.09.00 · Navigation Compose 2.10.2 · Hilt 2.60.1 · androidx.hilt (hilt-work) 1.4.0 · WorkManager 2.12.0 · core-ktx 1.19.1 · lifecycle 2.11.0 · activity-compose 1.13.0. Room, DataStore, Retrofit etc. entram nos marcos em que forem usados.
- **12/10/2026 · Build com o JDK do Android Studio** (`android-studio/jbr`). Motivo: o Java do sistema é o 25; usar o mesmo JDK do Studio evita um segundo daemon do Gradle. No terminal: `JAVA_HOME=<pasta do Android Studio>/jbr ./gradlew …`.
- **12/10/2026 · `compileOptions` em Java 17** (o template trouxe 11). Motivo: a spec pede JDK 17.

## Interface

- **12/10/2026 · Tema escuro e tons não fixados pela seção 9 gerados com `material-color-utilities` 0.3.0** (`SchemeTonalSpot`, semente `#1565C0`), o mesmo algoritmo do Material Theme Builder. **Desvio:** o `tertiary` gerado é rosado (`#DCBCE1` no escuro, container `#F9D8FD` no claro); foi trocado pela paleta tonal de `#42A5F5` (tons 80/20/30/90 no escuro, 90/10 no container claro). Motivo: a paleta da marca é só azul.
- **12/10/2026 · Ícones das abas como vetores em `res/drawable`** (Material Icons, Apache 2.0) em vez da biblioteca `material-icons`. Motivo: a biblioteca não está mais no BOM do Compose e seriam 4 ícones.
- **12/10/2026 · Rotas das abas em texto** (`today`, `agenda`, `tasks`, `settings`) em vez de rotas tipadas com kotlinx.serialization. Motivo: solução mais simples para o M0; dá para migrar quando houver telas com argumentos (editor, M4).
- **12/10/2026 · `AppLogger` grava em `files/logs/app.log` com rotação em 512 KB** (um backup `app.log.1`, no máximo ~1 MB no aparelho), numa thread própria. Motivo: o "Exportar diagnóstico" (F10) precisa de um arquivo, sem ocupar espaço sem limite.

## M1 · Dados locais e demonstração

- **02/11/2026 · Room 2.8.4, DataStore Preferences 1.1.7, kotlinx.serialization JSON 1.9.0 e Robolectric 4.16.1.** Room usa o plugin `androidx.room`, KSP e schema exportado em `app/schemas/`; eventos e tarefas têm chave composta `(accountId, localId)`, e testes de DAO rodam em banco in-memory com Robolectric. Motivo: versões estáveis compatíveis com o build do M0; separar contas nas chaves e persistir a flag do modo demonstração sem depender do Google.
- **02/11/2026 · Fontes falsas só são usadas se a flag do DataStore estiver ativa em debug.** O release nunca oferece nem ativa a demonstração; login real, rede, envio do outbox e agendamento de alarmes entram em M3/M4/M5. O worker já percorre a ordem das quatro etapas e grava o download em transação no Room. Motivo: cumprir M1 sem antecipar o login nem simular envio ao Google.
- **02/11/2026 · Chaves dos itens de demonstração são estáveis e as datas são relativas ao dia local.** A importação substitui os dados sincronizados e marca itens que sumiram como excluídos, mas preserva itens com alterações pendentes no outbox. Motivo: reabrir o app sem duplicar itens e manter o comportamento offline-first.

## M2 · Hoje

- **05/11/2026 · Regras da Hoje num `TodayPlanner` puro**, testado com JUnit sem Android (seções, ordem, linha "agora", saudação). O `TodayViewModel` só junta os `Flow` do Room e um relógio que bate na virada de cada minuto, que move a linha "agora" e troca o dia depois da meia-noite. Motivo: a spec pede testes de ViewModel, mas o projeto não tem `kotlinx-coroutines-test`; testar a lógica fora do ViewModel cobre as regras sem biblioteca nova.
- **05/11/2026 · Saudação: "Bom dia" das 05:00 às 11:59, "Boa tarde" das 12:00 às 17:59, "Boa noite" das 18:00 às 04:59.** No modo demonstração não há conta, então a saudação sai sem nome; o primeiro nome entra no M3 com o login. Motivo: a spec não define os horários nem o caso sem conta.
- **05/11/2026 · Linha "agora" depois de todo evento que já começou** (inclusive o que está acontecendo) e só quando há eventos com hora. Motivo: o evento em andamento fica acima da linha, como no Google Agenda; sem eventos, a linha sozinha não informa nada.
- **05/11/2026 · Puxar para atualizar chama o `SyncCoordinator` direto no ViewModel**, o mesmo pipeline do `SyncWorker`, protegido pelo mesmo `Mutex`. A sync ao abrir o app continua no WorkManager. Motivo: o indicador precisa saber quando a sync termina; com o WorkManager seria preciso observar o `WorkInfo`. Rever no M3, quando houver rede e erros a mostrar.
- **05/11/2026 · "Concluídas hoje" = `status = completed` com `completedAt` no dia local, sem as tarefas ocultas (`hidden`)** (ocultas são as que o usuário limpou no Google). Atrasadas = não concluídas com `dueDate` antes de hoje; tarefa sem data nunca fica atrasada.
- **05/11/2026 · Cartões de evento e de tarefa compartilhados entre Hoje e Agenda** (`ui/components/ItemCards.kt`), com horário relativo ao dia ("ontem, 22:00 – 01:00") e "Dia inteiro, até d/M" nos eventos de vários dias. Motivo: a F5 pede a lista da Agenda no mesmo formato da Hoje.
- **05/11/2026 · Demonstração ganhou "Semana de provas"**, evento de dia inteiro de ontem até amanhã. Motivo: a F4 pede eventos de dia inteiro de vários dias, e a demonstração não tinha nenhum.
- **05/11/2026 · Limitação conhecida (do M1): `Instant` é gravado como texto ISO e comparado como texto no SQL.** Dois horários no mesmo segundo, um com fração e outro sem, podem ficar na ordem errada (erro de no máximo 1 s nas bordas do dia). Corrigir antes do M3, com horários do Google, gravando em milissegundos (migração do schema v1 para v2).
- **11/11/2026 · `Instant` passou a ser gravado em milissegundos (schema v2), o que resolve a limitação acima.** A migração `MIGRATION_1_2` recria as cinco tabelas com colunas `INTEGER` e converte cada texto ISO com `Instant.parse`, em Kotlin, porque o SQLite não troca o tipo de uma coluna e o `strftime` perderia a fração de microssegundos. Precisão de milissegundo, a mesma das APIs do Google. Testes em `MigrationTest` (dados preservados e ordem correta no mesmo segundo).
- **11/11/2026 · `googleid` 1.2.0, não 1.2.1.** A 1.2.1 foi compilada com Kotlin 2.4 e o projeto usa Kotlin 2.2.10; o compilador recusa os metadados. Credential Manager 1.6.0 e play-services-auth 22.0.0 (já tem `clearToken` e `revokeAccess`).
- **11/11/2026 · Escopo desmarcado no primeiro login: o app fica no onboarding** com a explicação e o botão "Pedir de novo", em vez de entrar com só metade da sync. Motivo: solução mais simples para o M3; a sync parcial pode vir depois se fizer falta.
- **11/11/2026 · O `idToken` só é decodificado localmente para ler o `sub`**, sem verificar a assinatura: veio direto do Credential Manager e não há backend que precise confiar nele.
- **12/11/2026 · Item apagado no Google é apagado de verdade do Room no fluxo Google** (o M1 da demonstração só marcava `deleted`). Motivo: a 7.2 diz "apagar", e as linhas marcadas acumulariam a cada sync da janela.
- **12/11/2026 · `parentId` das tarefas guarda o id local da tarefa-mãe**, traduzido do `parent` do Google na sync, porque as telas agrupam pelo id local.
- **12/11/2026 · Retrofit 3.0.0 + OkHttp 5.5.1**, com o plugin `kotlin.plugin.serialization` na versão do Kotlin do projeto. O `Authenticator` do OkHttp usa `runBlocking` para renovar o token: roda na thread de rede do OkHttp, nunca na principal.
- **12/11/2026 · Erro definitivo encerra o `SyncWorker` com `Result.success()`** e fica para a próxima sync; só erro transitório usa o `Result.retry()` do WorkManager.
- **12/11/2026 · Modo Teste do Google Cloud exige a conta em "Usuários de teste".** Sem isso o Google responde `403 access_denied` antes da tela de consentimento. Vale para qualquer conta nova enquanto o app estiver em modo Teste.
- **12/11/2026 · Escrita (M4) sem as repetições de 1/2/4 s da 7.2**: o outbox usa só as novas tentativas de 1/5/15/60 min da 7.2.1, para não repetir um POST que pode ter dado certo.
- **12/11/2026 · 401 no envio conta como erro transitório** (a autorização pode voltar na próxima sync), não como falha definitiva do item.
- **12/11/2026 · Modo demonstração não envia o outbox**: as edições ficam PENDING no aparelho e a sync da demonstração não as sobrescreve.
- **12/11/2026 · Editor de evento: data única com início e fim**; fim antes do início passa da meia-noite. Dia inteiro tem "Até" (inclusivo na tela, exclusivo no Google). Horários não tocados mantêm os instantes originais.
- **12/11/2026 · Limitação conhecida (7.4): `BOOT_COMPLETED` só chega depois do primeiro desbloqueio** após reiniciar; um alarme que cairia antes disso não toca. Direct Boot fica para depois do MVP.
- **12/11/2026 · Marca `⏰` vinda do Google cria o alarme da tarefa só se ainda não houver alarme local**; alarme desligado no app fica `OFF` e a marca é removida no envio, para não ressuscitar.
- **12/11/2026 · Alarme de evento AUTO cria a linha `AlarmEntity` só quando entra na janela**; o id dela é o `requestCode`.
- **12/11/2026 · Notificações só depois de conferir `POST_NOTIFICATIONS`** (Android 13+); sem a permissão, a Hoje mostra a faixa "Alarmes desativados".
- **12/11/2026 · Acréscimo ao escopo do M6: "Desligar alarme da série inteira"** para eventos recorrentes. Motivo: séries diárias geram um alarme por ocorrência, e desligar uma a uma não é prático. A escolha é local, como todo alarme (7.4).
- **12/11/2026 · Desligar a série vale só para ocorrências em AUTO**; uma ocorrência com alarme próprio (minutos antes ou hora escolhida) continua tocando, sem perguntar. Motivo: o alarme próprio é uma escolha explícita mais específica que a da série.
- **12/11/2026 · Foto da conta sem biblioteca de imagens**: baixada uma vez por URL (`URLConnection` + `BitmapFactory`, só na memória) a partir do endereço do Google que veio no login; sem foto ou sem internet aparece a inicial. Motivo: evitar Coil/Glide fora da lista da seção 5 por uma imagem só.
- **12/11/2026 · Som do alarme pelo seletor do sistema (`ACTION_RINGTONE_PICKER`, tipo alarme)**; "Padrão" grava nada e segue o padrão do celular. Se o som escolhido sumir ou não tocar (ex.: arquivo do armazenamento sem permissão de mídia), o `AlarmService` toca o padrão. Motivo: o alarme nunca pode ficar mudo.
- **12/11/2026 · Hora da última sync no DataStore de ajustes** (`last_sync_at`), gravada só quando a sync chega ao Google (ou à demonstração); apagada no "Desconectar" junto com os ajustes.
- **12/11/2026 · Alarme padrão de evento novo com opções fixas** (na hora, 5, 10, 15, 30, 60 min), sem "desligado": para não ter alarme, basta desligar no editor.
- **12/11/2026 · "Exportar diagnóstico" filtra o log de novo antes de sair do aparelho** (e-mails, `Bearer` e tokens `ya29.`), além da regra do `AppLogger`. O arquivo fica em `cache/diagnostics`, apagado a cada exportação, e sai só pelo compartilhamento escolhido pelo usuário.
- **12/11/2026 · Alarme padrão de evento novo em chips (`FilterChip` + `FlowRow`)**, não em botões segmentados: seis opções numa fileira cortavam os rótulos no celular.
- **13/11/2026 · Depois de reiniciar, a tabela `alarms` não vale como espelho do `AlarmManager`**: o `BootReceiver` zera `scheduled` antes de reagendar, em toda ação dele (registrar de novo com o mesmo `requestCode` só substitui). Motivo: num celular de teste os alarmes sumiam depois do reinício até o app ser aberto.
- **13/11/2026 · Conta ativa em segundo plano sem limite de tempo** (`ActiveAccount.current()`): `null` só quando não há conta salva. Motivo: com o limite de 2 s, uma leitura lenta do DataStore logo depois de ligar o celular parecia "desconectado" e cancelaria todos os alarmes.
- **13/11/2026 · Aviso de alarme no passado no editor** (M7): só para item novo ou quando a hora/o alarme mudou; AUTO fica de fora (segue os lembretes do Google). Um segundo "Salvar" salva assim mesmo. Motivo: no celular, um evento salvo segundos depois da hora do alarme ficou sem alarme e sem aviso.
- **13/11/2026 · Falha de sync guardada no DataStore** (`last_sync_failed`), não só na memória, para a faixa aparecer também depois de uma sync em segundo plano. Uma faixa só, para offline e para erro do Google: nos dois casos as mudanças ficam no celular.
- **13/11/2026 · Notificação de reconexão uma vez por queda** (quando o estado passa a `NEEDS_REAUTH`), não a cada sync; some ao reconectar.
- **13/11/2026 · Backup do Android desligado** (`allowBackup=false`, regras de nuvem e de transferência excluindo tudo). Motivo: seção 12, nenhum dado sai do celular; depois de restaurar, basta entrar de novo.
- **13/11/2026 · Chave de release fora do repositório**, com senha aleatória longa (`key.properties` e keystore nunca são versionados). Motivo: sem a chave não há como atualizar o app instalado, então ela fica guardada à parte.
- **13/11/2026 · Ícone sem texto**: calendário branco com sino sobre `#1565C0`; a mesma camada branca serve de ícone monocromático.
- **15/11/2026 · Lembretes e alarmes com os limites do Google Agenda** (decisão do dono do projeto): de 0 a 40320 min (4 semanas) antes, no máximo 5 por evento, como na referência `events` da Calendar API (conferida em 15/11). Sem lembrete só local acima disso. Unidades do editor: minutos, horas, dias e semanas (meses e ano passariam do limite).
- **15/11/2026 · AUTO toca em cada lembrete do Google**, não só no mais antecipado: um evento com 1 dia e 2 h toca as duas vezes. Cada alarme tem uma linha em `alarms` (coluna `slot`, 0 a 4; migração 2→3); a linha 0 guarda a escolha do usuário (modo, minutos, hora). OFFSET e TIME continuam com um alarme só. Motivo: cada lembrete gera o seu alarme; soneca e dispensa ficam por alarme.
- **15/11/2026 · Evento novo passa a nascer em AUTO** (com o lembrete do "Alarme padrão para novos eventos"), em vez de OFFSET com o mesmo valor. Toca no mesmo horário de antes e também nos lembretes que o usuário acrescentar.
- **15/11/2026 · Lembretes passados de um AUTO não avisam um a um**: o aviso "Começa em breve" sai só quando até o último (mais perto do início) já passou; no editor, o aviso de alarme no passado vale para AUTO na mesma regra.
- **15/11/2026 · Tarefas ficam como estão** (decisão do dono do projeto): data e hora específicas, alarme na hora, sem vários lembretes.
- **15/11/2026 · Seletor de mês da Agenda com o `DatePickerDialog` do Material 3**, aberto ao tocar no intervalo da semana. Os quadradinhos dos dias continuam escolhendo o dia.
- **15/11/2026 · Lembretes por e-mail vindos do Google não são guardados** (só `popup`, como antes); ao salvar os lembretes no app, o evento fica só com os de notificação. Limitação conhecida.
- **15/11/2026 · Projeto em fases**: a Fase 1 (M0 a M7, a especificação original) terminou em 13/11; daqui em diante, correções e melhorias formam a Fase 2, com uma sprint numerada por pedido.
- **15/11/2026 · Várias contas Google** (Fase 2, Sprint 2), no máximo 3. Decisões do dono do projeto:
  - **Cores RGB puras por lugar:** c1 azul `#0000FF`, c2 verde `#00FF00`, c3 vermelho `#FF0000`.
  - **Lugares fixos:** cada conta fica no lugar em que entrou. Quem sai libera o lugar e leva a cor, os eventos e as tarefas dela; as outras mantêm cor e ordem. A próxima conta conectada ocupa o primeiro lugar livre.
  - **Tarefas também levam a cor da conta.**
  - Fora do escopo: mais de 3 contas, outras agendas da mesma conta (o app não usa `calendarList`), mover item entre contas, cor livre, várias contas no modo demonstração.
- **11/12/2026 · Sprint 3: modos Agenda e Hábitos** (pedido do dono do projeto, no lugar do esboço de 10/12, que tinha os Hábitos como 4ª aba da barra). O app tem dois modos, cada um com o seu espaço:
  - **Barra superior:** à esquerda, o nome do modo atual ("Agenda" ou "Hábitos"); à direita, um avatar **quadrado** (cantos arredondados de 8 dp) que abre o Perfil. Pedido do dono do projeto.
  - **Troca de modo ao tocar no nome** (menu com os dois modos). Escolha do Claude: o dono do projeto não disse como trocar, e o nome do modo no canto já é o lugar natural.
  - **O app abre no último modo usado** (`app_mode` no DataStore de ajustes; o "Desconectar" apaga junto e volta para Agenda). Escolha do Claude.
  - **Modo Agenda:** barra inferior Hoje · Agenda · Tarefas. **Ajustes saiu da barra e virou a tela Perfil** (a mesma tela, com título "Perfil" e seta de voltar), como no esboço de 10/12.
  - **Modo Hábitos:** tela "Em breve", sem barra inferior, até a sprint dos hábitos.
  - **A saudação ("Boa noite" e a data) continua no topo da Hoje**, abaixo da barra. Escolha do Claude; sai se o dono do projeto preferir.
  - **Editor e Perfil ocupam a tela inteira**, sem a barra superior nem a inferior (antes, a barra inferior aparecia também no editor).
  - **Foto da conta num carregador único** (`ProfilePhotoLoader`, só na memória), para a barra e o Perfil não baixarem a foto duas vezes.
- **11/12/2026 · Sprint 3: cor e animação de cada modo** (pedido do dono do projeto): azul na Agenda (o azul do tema) e verde nos Hábitos (`#2E7D32` no claro, `#8AD58E` no escuro, com o mesmo contraste AA). A barra superior tem um degradê na cor do modo, do topo (atrás da hora e da bateria) até sumir; a cor muda aos poucos (450 ms) ao trocar de modo. O nome do modo desliza para dentro, a seta do menu gira ao abrir, o menu mostra uma bolinha com a cor de cada modo, e o avatar ganha borda e fundo na cor do modo. A tela desliza para o lado: Hábitos entra pela direita, Agenda pela esquerda. As outras navegações continuam com o esmaecer padrão.
- **11/12/2026 · Troca de modo num toque, sem menu** (pedido do dono do projeto, substitui o menu Agenda/Hábitos): tocar no nome do modo vai direto para o outro. Ao lado do nome, um ícone de troca (⇄) na cor do modo, que gira meia volta a cada troca, mostra que o nome é tocável. O leitor de tela diz "Modo atual: Agenda. Tocar para ir para Hábitos".
- **11/12/2026 · Sprint 4: hábitos com a grade do mês** (pedido do dono do projeto). Regras dele: cada dia é um quadradinho no estilo do GitHub; cada hábito vale uma parte igual do quadradinho, que fica verde de baixo para cima (1 hábito feito de 1 = cheio; 1 de 2 = metade; 3 hábitos = terços). Escolhas do Claude, abertas a mudança:
  - **Hábitos só no celular** (tabelas `habits` e `habit_checks`, migração 3→4), nunca no Google: a API do Google Tasks não tem repetição.
  - **Todos os hábitos são diários.** Dias da semana escolhidos ficam para depois, se o dono do projeto quiser (mudariam o total de cada dia).
  - **Um hábito conta a partir do dia em que foi criado** (`createdOn`): criar um hábito novo não esvazia o verde dos dias anteriores.
  - **Excluir um hábito apaga os dias marcados dele** (`ON DELETE CASCADE`), com confirmação; os dias passados são recalculados sem ele.
  - **Grade do mês como no GitHub:** uma coluna por semana, linhas de domingo (em cima) a sábado; setas para os meses anteriores (não passa do mês atual). Número do dia no canto de cada quadradinho, para achar o dia.
  - **Marcar:** abaixo da grade, os hábitos do dia escolhido com caixa de marcar; o dia escolhido começa em hoje, e tocar num dia passado permite corrigir. Dias futuros não podem ser marcados.
  - **"Média do mês"** sobre os dias até hoje que têm hábitos (base para a meta mensal futura).
  - **O "Desconectar" completo apaga também os hábitos** (`clearAllTables`, como todo dado do celular). Desconectar uma conta só (Sprint 2) não mexe neles.
- **11/12/2026 · Dias passados fortes, futuros apagados na grade** (pedido do dono do projeto): dia que já passou (e hoje) em cinza mais forte (`surfaceDim` no claro, `surfaceContainerHighest` no escuro), com borda fina e número escuro; dia futuro em cinza claro meio transparente, sem borda, com o número apagado.
- **12/12/2026 · Sprint 5: animações e grade de hábitos de ponta a ponta** (pedido do dono do projeto: "deixar o app com algumas animações" e "a tela de hábitos precisa preencher os lados da tela, de forma que os itens fiquem uniformes"). Escolhas do Claude, abertas a mudança:
  - **Grade de hábitos ocupando toda a largura:** os quadradinhos dividem a largura entre a coluna dos dias da semana e a borda (16 dp de cada lado), todos do mesmo tamanho. Saiu o limite de 44 dp, que deixava uns 60 dp vazios de cada lado num celular comum. Ficou um limite de 72 dp só para tablet e paisagem, onde a grade ficaria alta demais. Consequência: a grade ficou mais alta (no emulador de 411 dp, quadradinhos de uns 65 dp num mês de 5 semanas) e um mês de 6 semanas tem quadradinhos um pouco menores; a altura muda com animação ao trocar de mês.
  - **Mês e semana deslizam para o lado, como virar página:** o próximo entra pela direita e o anterior pela esquerda, com esmaecer (320 ms). Na grade de hábitos, o título do mês e a grade; na Agenda, a fileira dos 7 dias. Cada mês sai com os seus próprios dados (`contentKey` = mês), para a grade que sai não piscar vazia.
  - **Itens das listas entram, saem e mudam de lugar com animação** (`Modifier.animateItem()`, num `AnimatedItem` em `ui/components/ListAnimations.kt`) em Hoje, Agenda, Tarefas e Hábitos: concluir uma tarefa, criar ou excluir um hábito e trocar de dia não fazem mais a lista pular.
  - **O dia que fica 100% verde dá um pulinho** (cresce 12% e volta com mola), logo depois de o verde chegar ao topo. Só na mudança: abrir a tela ou trocar de mês não faz os dias cheios pularem.
  - **O título do dia escolhido nos hábitos troca com esmaecer** (200 ms).
  - **Sem animação nova em telas de formulário** (editor, Perfil): ali animação atrapalha mais do que ajuda. As animações do Compose seguem a escala de animação do Android, então quem desliga as animações em Opções do desenvolvedor ou Acessibilidade não as vê.
- **12/12/2026 · Sprint 6: meta mensal dos hábitos** (ideia do dono do projeto de 10/12: "porcentagem mínima, definida antes, de hábitos concluídos no mês"; pedido de 12/12 para seguir com a próxima sprint). Ela fecha o primeiro bloco da nota de ideias (hábitos + quadro + meta); níveis e prestígio vêm depois e podem usar a meta batida para dar XP. Escolhas do Claude, abertas a mudança:
  - **Meta geral, sobre a "Média do mês"** (todos os hábitos juntos), não uma por hábito: é o número que a tela já mostra.
  - **De 10% a 100%, de 5 em 5**; a primeira sugestão é 70%.
  - **A meta continua nos próximos meses até ser mudada** (cada mês sem meta própria usa a última definida antes dele). "Remover meta" grava o mês sem meta, e a meta para de continuar dali em diante.
  - **Só a meta do mês atual pode ser definida ou mudada.** Um mês que acabou fica com a meta que tinha e mostra "Meta batida" ou "Meta não batida". Para valer "definida antes", basta definir uma vez: ela já vale para os meses seguintes.
  - **No mês atual, a comparação é com a média até hoje** ("Na meta até agora" ou "Faltam N pontos para a meta"), como a média já era calculada na Sprint 4. A comparação usa o percentual mostrado na tela (69,6% aparece como 70% e alcança uma meta de 70%).
  - **Barra da meta:** a média enche a barra em verde (com animação) e um traço fino marca a meta.
  - **Banco v5:** tabela `habit_goals` (`month` `yyyy-MM`, `percent` nulo = sem meta), migração 4→5 no `MigrationTest`. Só no celular, como os hábitos; o "Desconectar" completo apaga também.
- **12/12/2026 · Sprint 7 (plano): respostas do dono do projeto sobre o modo Metas.** O plano (documento interno, não publicado) foi revisado com estas decisões:
  - **Só metas de hábitos.** Não haverá metas livres de contagem nem de concluir; toda meta tem pelo menos um hábito anexado.
  - **Medida em número de vezes** ("treinar 12 vezes"), e não em % dos dias. Saíram do modelo as colunas `kind`, `count`, `doneOn` e `targetPercent`, e a tabela `goal_month_targets`. A meta mensal da Sprint 6, que é em %, deixa de ser "uma meta como as outras"; o destino dela é a pergunta 4, ainda em aberto.
  - **Troca entre os três modos arrastando para os lados**, na ordem Agenda, Hábitos e Metas, sem dar a volta. O toque no nome continua como atalho.
  - **Conflito aberto (pergunta 11):** o arrasto lateral da Agenda já troca a semana. A proposta é que ele valha só na faixa dos 7 dias.
  - **Cor do modo Metas: amarelo em degradê.** No tema claro, o texto usa um amarelo-escuro, por causa do contraste AA.
  - **Anexar pelos dois lugares:** pelo editor da meta e pelo menu ⋮ do hábito.
  - **Lembrete abaixo do alvo:** fica para depois.
  - **XP na sprint de níveis:** cada hábito concluído dá pouco XP, um dia inteiro completo dá XP moderado, uma série de dias seguidos dá muito XP e aparece destacada no calendário, e uma meta batida também dá XP. Nada disso precisa ser guardado na Sprint 7, porque tudo é calculado de `habit_checks` e das tabelas de metas.
  - **Em aberto:** prazo (3), Sprint 6 no celular (10, "decide depois"; ela continua fora do celular), arrasto na Agenda (11) e soma das vezes com mais de um hábito (12).
  - **Pergunta 4, respondida depois, olhando um esboço:**
    - a barra "Meta: 70%" da Sprint 6 sai da tela Hábitos, junto com o diálogo de %;
    - no lugar dela entra o resumo "Metas deste mês", com uma linha por meta, a contagem e a porcentagem ao lado ("Treinar 7/12 · 58%");
    - a tabela `habit_goals` deixa de existir;
    - os cartões do modo Metas usam o mesmo formato.
  - **Cor de cada aba:** Agenda azul, Hábitos verde e Metas amarelo. Dentro de cada aba vale a cor dela, então o resumo das metas na tela Hábitos é verde.
  - **Pergunta 11:**
    - a barra de cima (nome do modo e ícone do perfil) fica fixa e não desliza na troca de modo;
    - a faixa dos dias da Agenda fica embaixo dela, e arrastar nessa faixa troca a semana;
    - proposta a confirmar: arrastar no resto da tela troca o modo.
  - **Pergunta 12: alvo separado por hábito** dentro da meta. O `targetCount` foi de `goals` para `goal_habits`.
    - A porcentagem da meta é a soma das vezes (cada hábito limitado ao seu alvo) dividida pela soma dos alvos.
    - Proposta a confirmar: a meta só conta como batida com todos os hábitos no alvo.
  - Continuam em aberto o prazo (3) e a Sprint 6 no celular (10).
  - **Dia perfeito (pedido do dono do projeto, 12/12):** quando todos os hábitos de um dia estão feitos, o dia ganha um **círculo dourado cintilante**.
    - Entra na Sprint 7 porque não depende do banco (seção 5.5 do plano).
    - É a única exceção à cor por aba.
    - Fica parado com "Remover animações".
    - Na sprint de níveis, é o "dia inteiro completo" que dá XP, e a série liga os círculos.
    - Pergunta 13: aparece nos dois lugares, na grade de hábitos e na faixa dos dias da Agenda. Na grade, o quadradinho continua verde por dentro, com o anel em volta.
  - **Pergunta 3 (prazo): o prazo é o dia.**
    - Um hábito pode ser marcado ou desmarcado no próprio dia e no dia seguinte ("vai que tenha treinado mas esqueci de marcar"). Depois disso, o dia fica travado.
    - Vale para todos os hábitos e muda a Sprint 4, que deixava marcar qualquer dia passado.
    - Isso torna definitivos as metas, o dia perfeito e o XP de um dia depois que ele trava.
    - Proposta a confirmar: as vezes de uma meta contam no mês do calendário ("Metas deste mês"). Nesse caso, saem as colunas `period` e `endDate`.
  - **Confirmações de 12/12:**
    - **Arrastar para trocar de modo só no título** (canto superior esquerdo). O resto da tela não troca de modo, e a faixa dos dias da Agenda troca a semana.
    - **Meta com vários hábitos:** só conta como batida quando todos atingem o alvo mínimo.
    - **Aviso do dia seguinte:** no dia D+1, um aviso no app pergunta "Você esqueceu de anotar algum hábito ontem?" e deixa marcar os hábitos de ontem antes de o dia travar. Depois, decidido: **só aparece quando o usuário toca em ontem** para mudar um hábito, nunca sozinho ao abrir o app ("senão vai ficar muito chato").
    - **Requisito: dados locais, que o usuário pode apagar e exportar.** Metas e marcações ficam só no celular. "Apagar todos os meus dados" vem junto com a conta, e o desconectar completo já faz isso. "Exportar meus dados" é novo: JSON pelo menu de compartilhar. Toda tabela nova entra no exportar e no apagar.
    - **Período da meta: duas opções**, escolhidas no editor:
      - **mensal:** recomeça todo dia 1, e cada mês tem o resultado "batida" ou "não batida";
      - **sem data limite:** conta desde a criação até bater a meta ou até o usuário retirá-la, e nunca fica "não batida".
      - O banco ganha a coluna `period` (`MONTHLY`/`OPEN`). A data em que a meta bateu é calculada, e não guardada.
    - **A confirmar:** em que sprint entra o exportar. A Sprint 6 no celular (pergunta 10) continua sem resposta.
  - **Exportar e importar (conferido no código em 12/12):**
    - Existe "Desconectar", que na última conta apaga tudo com `clearAllTables` e o DataStore. Existe "Exportar diagnóstico", só com o registro do app.
    - **Não existem** "Exportar meus dados" nem importação, e o backup do Android está desligado. Por isso, hoje, trocar de celular perde os hábitos.
    - Proposta: **Sprint 8 "Meus dados"**:
      - exportar JSON (hábitos, marcações, metas e ajustes; sem agenda e tarefas, que voltam do Google; sem tokens nem e-mails);
      - importar, que substitui os dados deste celular depois de confirmar;
      - o "Desconectar" da última conta dizendo que apaga tudo;
      - um teste que garante que toda tabela entra no exportar, no importar e no apagar.
    - O exportar é uma saída de dados nova, sempre a pedido do usuário. Isso ajusta a seção 12 da especificação.
- **12/12/2026 · Sprint 7: modo Metas, implementação** (pedido do dono do projeto: "finalizar a parte do sprint 6 e começar a sprint 7"). Segue o plano interno da sprint. Escolhas do Claude onde o plano deixava espaço, abertas a mudança:
  - **Sprint 6 juntada à 7 (caminho A, resposta 10).** A v5 foi reescrita. A `habit_goals`, o `MonthlyGoal`, a barra de % e o diálogo saíram, e a "Média do mês" (que já existia na Sprint 4) ficou.
  - **Porcentagem arredondada para baixo:** 7/12 mostra 58%, e 100% só aparece quando a meta foi batida.
  - **Alvo inicial de 10 vezes** ao anexar um hábito, pelo editor ou pelo menu ⋮. O alvo vai de 1 a 999.
  - **Meta sem data limite só aparece no mês atual.** As mensais aparecem em todo mês desde a criação. Para reabrir uma meta sem data limite já batida, basta subir o alvo no editor (não há botão "Reabrir").
  - **"Metas deste mês" some quando não há metas no mês.** Mostra também as metas sem data limite (o total desde a criação).
  - **O aviso de ontem só aparece na grade de Hábitos** (ao tocar em ontem, ou ao marcar um hábito com ontem selecionado). Na faixa da Agenda, tocar num dia continua só escolhendo o dia dos eventos.
  - **Dia travado:** dá para tocar e ver, mas as caixas ficam desligadas, com o aviso "Dia fechado".
  - **Anel dourado desenhado por fora do quadradinho.** Assim não cobre a borda de seleção. Há uma só animação de brilho para a tela toda, ela fica parada com "Remover animações", e o brilho fica mais forte uma vez, quando o dia se completa.
  - **Arrastar na Agenda:** a faixa dos dias troca a semana. O resto da tela absorve o arrasto sem reagir, porque sem isso arrastar sobre a lista abria o evento embaixo do dedo (visto no emulador).
  - **Área de arrasto do título:** 60% da largura da barra, e o arrasto precisa passar de 56 dp. Nas pontas, o nome cede só um pouco e volta.
  - **Ícone de cada modo ao lado do nome** (pedido do dono do projeto, 12/12), no lugar das setas de troca:
    - Agenda: calendário;
    - Hábitos: personagem correndo (o hábito de todo dia; ele sugeriu "pode ser um personagem");
    - Metas: estrela.
    - O ícone tem a cor do modo e aparece com esmaecimento e crescendo na troca. O `ic_swap` saiu.
- **12/12/2026 · Sprint 8 trocada: XP, níveis, prestígio e personalização** (pedido do dono do projeto: "troca a Sprint 8 pelo sistema de XP e de níveis"). A sprint "Meus dados" passa para depois. Plano interno, só proposta até as respostas da seção 10. Propostas do Claude:
  - O XP fica num livro-caixa (`xp_ledger`) gravado quando o dia trava (D+2). Hoje e ontem aparecem como provisório.
  - O nível sai da soma do livro mais os prestígios feitos; nada de nível guardado à parte.
  - Curva `80 + 12 × N`, que dá 68.600 XP até o 100, uns 2 anos para quem é constante.
  - Prestígio por botão, sem zerar nada e guardando o XP excedente.
  - **Respostas de 12/12 (segunda mensagem):** "2 anos vai demorar muito", então a curva passa a ser `30 + 3 × N` (18.150 XP até o 100: nível 10 em ~5 dias, nível 100 em ~6 meses). As cores do app ficam como estão. A recompensa é um **tema visual por prestígio** (a cada 10 níveis), que muda o visual dos cartões, da grade, do anel e dos ícones sem mudar a estrutura (exemplos dele: militar no 30, espaço no 40). Proposta de 10 temas e da 8A com os 2 primeiros no plano interno.
  - **Respostas de 12/12 (terceira mensagem):**
    - valores de XP mantidos;
    - prestígio por um botão especial no Perfil;
    - categorias com o nome do tema;
    - nível na Hoje, no avatar e no Perfil;
    - o XP de hábito excluído continua valendo;
    - ao subir de nível, uma animação no estilo do tema seguinte;
    - comemorações com som;
    - uma sprint só, grande, em 2 partes (motor e 2 temas; depois os outros 9);
    - lista de temas aprovada.
    - Em aberto: o que conta como série e se o histórico antigo vale XP.
  - **Últimas respostas (12/12), plano fechado:**
    - **Série:** conta os dias com **pelo menos um hábito**. O **dia perfeito** continua sendo o de todos os hábitos.
    - **Histórico antigo:** é **legado**. Não vira XP, e todos começam no nível 0 a partir do dia em que a Sprint 8 chega (`xpStart`).
- **12/12/2026 · Sprint 8, parte 1: XP, níveis, prestígio e temas Padrão e Natureza.** Escolhas do Claude onde o plano deixava espaço, abertas a mudança:
  - **Modo demonstração:** o histórico inventado conta XP (`xpStart` = criação do hábito mais antigo), para dar para mostrar os níveis. No uso real, `xpStart` é o dia em que a Sprint 8 chega, e o que vem antes é legado.
  - **Categoria antes do primeiro prestígio:** "Padrão". Depois, leva o nome do tema do último prestígio.
  - **Prestígio sem o tema pronto:** é possível prestigiar no 20 antes da parte 2. A tela avisa "O tema Retrô chega na parte 2", e o prestígio fica contado.
  - **Animação e som de subir de nível:** seguem o estilo do próximo tema (folhas caindo no caminho para a Natureza). Se esse tema ainda não existe, usam as estrelas do Padrão. O prestígio tem uma fanfarra.
  - **Sons sintetizados no próprio projeto** (WAV curtos em `res/raw`), sem baixar nada. Só tocam com o celular no modo normal (nem silencioso nem vibrar), e há uma chave "Sons das comemorações" no Perfil, ligada por padrão.
  - **Até onde o tema vai:**
    - Aplica nos cartões (Hoje, Agenda, Tarefas e Metas), nos dias da grade, no anel do dia perfeito, no personagem de Hábitos, no enfeite da barra e na fonte do título do modo.
    - As cores nunca mudam.
    - Natureza: cartões e dias em forma de folha, com o canto do número quase reto para ele não ser cortado; anel verde-dourado; plantinha; folha na barra; títulos em fonte serifada.
  - **Série na grade:** um elo dourado entre dias seguidos da mesma coluna (de sábado para domingo não há elo, porque a semana vira de coluna). Acima da grade, "Série: N dias".
  - **"Hoje e ontem: +N XP (em aberto)":** é o XP que ainda pode mudar, porque esses dois dias ainda não travaram.
- **12/12/2026 · Sprint 8: XP no celular, ligado ao ID da conta** (decisão do dono do projeto: "mantém local", e depois: "mantenha local o armazenamento, mas mantenha uma conexão entre contas, mantenha um ID").
  - **Guardado no celular, sem nuvem:** o XP, os prestígios e o início do XP ficam no aparelho.
  - **Ligado à conta:** cada registro do livro-caixa (`xp_ledger.ownerId`) e as preferências de nível (`xp_start_<id>`, `prestiges_<id>`…) levam o **`sub` do Google** da conta na primeira posição. No modo demonstração, levam "demo". Nunca o e-mail.
  - **Outra conta no mesmo celular** começa os seus níveis do zero. Os níveis da primeira conta ficam guardados para quando ela voltar.
  - **Tema e som:** o tema escolhido e a chave de som são do aparelho, não da conta.
  - **Banco:** a v6 ainda não tinha sido publicada. Por isso, a coluna `ownerId` entrou na própria migração 5 → 6, sem criar uma v7.
  - **Para a sprint "Meus dados" (proposta, a decidir lá):**
    - o arquivo exportado leva o `sub` da conta junto com o XP, os prestígios e o tema;
    - ao importar, **XP e prestígios só entram se o `sub` bater com a conta conectada**. É assim que o nível 100 de uma conta não passa para outra;
    - hábitos, marcações e metas entram em qualquer conta, porque não dão nível: o que vem de antes de `xpStart` é legado;
    - o arquivo leva uma assinatura (HMAC) para barrar edição manual. Ela não resiste a quem desmontar o APK, mas como tudo é local, é o bastante para o uso normal.
- **12/12/2026 · Sprint 8, parte 2: os 9 temas que faltavam.** Seguem a tabela do plano, e as cores do app não mudam; muda o "estilo do anel". Escolhas do Claude:

  | Tema | Dias | Personagem | Animação | Som |
  |---|---|---|---|---|
  | Retrô | quadrados de pixel | bonequinho de pixel | pixels saltando | arpejo 8 bits |
  | Militar | insígnia octogonal | capacete | insígnia carimbada com raios | caixa e corneta |
  | Espaço | planetas | foguete | dobra espacial | varredura de sintetizador |
  | Oceano | gotas | peixe | bolhas subindo | bolhas |
  | Medieval | escudos | elmo de cavaleiro | coroa caindo com faíscas | fanfarra de metais |
  | Cyberpunk | hexágonos | robô | falha neon | arpejo picotado |
  | Zen | pedras | bonequinho meditando | pétalas | taça tibetana |
  | Steampunk | engrenagens | engrenagem | engrenagens girando | tique-taque e sino |
  | Lenda | estrelas | coroa | raios e estrelas douradas | acorde que cresce |

  - **Número do dia:** nas formas sem canto reto (todas as da tabela, menos Retrô e Medieval), o número fica no meio do dia, para não ser cortado.
  - **Fontes dos títulos:** só as do sistema (monoespaçada, sem serifa, serifada), para não embutir arquivos de fonte.
  - **Sons:** sintetizados no projeto, como os da parte 1.
- **12/12/2026 · Sprint 8, parte 3: tarefas valem 5 ou 10 XP** (pedido e respostas do dono do projeto). Escolhas do Claude:
  - **Sorteio num gatilho do SQLite** (`task_xp_on_insert`, depois de inserir em `tasks`), e não no código de cada tela ou da sincronização: tarefa criada no app, baixada do Google ou vinda da demonstração passam todas por ele.
  - **Sem `INSERT OR IGNORE` no gatilho:** o DAO grava tarefas com `INSERT OR REPLACE`, e o SQLite repassa essa regra para dentro do gatilho, que sortearia de novo a cada sincronização (o teste pegou isso). O gatilho só roda quando a tarefa ainda não tem valor.
  - **Valor numa tabela só do celular** (`task_xp`), nunca nas notas do Google. Se o app for reinstalado, as tarefas são sorteadas de novo, como o resto dos dados locais.
  - **Uma vez por tarefa:** o `refId` no `xp_ledger` é o `id` da `task_xp`. Desmarcar e marcar de novo depois do dia travar não paga de novo.
  - **Dia já gravado:** tarefa concluída num dia que já travou (feita no computador e sincronizada depois) é gravada direto, no dia da conclusão. O app grava de novo sempre que as tarefas concluídas mudam.
  - **Todas as contas conectadas** somam no nível da conta principal. Série e dia perfeito continuam só com hábitos.
- **14/12/2026 · Sprint 9: widget "Hoje" na tela inicial.** **Desvio da especificação:** a seção de fora do escopo listava widgets; o dono do projeto pediu um (14/12) e escolheu o conteúdo e a interação: "Hoje resumido" e "marcar direto". Escolhas do Claude:
  - **Jetpack Glance 1.2.0** (`glance-appwidget` e `glance-material3`, estáveis), e não `RemoteViews` à mão: escrito como Compose, com as cores do próprio app (`ColorProviders` com os esquemas claro e escuro do `Theme.kt`, que deixaram de ser `private`).
  - **Conteúdo, na ordem:** tarefas atrasadas, eventos de dia inteiro, tarefas sem hora e, por hora, eventos e tarefas com alarme. Evento com hora que já acabou sai; o que está acontecendo fica. Eventos cancelados não aparecem. No máximo 20 linhas; o resto vira "+ N itens no app". Regras puras em `TodayWidgetPlanner`, com testes.
  - **Hábitos só como contagem** ("Hábitos 2/3", dos hábitos que já existiam no dia), que abre o app no modo Hábitos. Marcar hábito pelo widget ficou de fora: o "Hoje resumido" escolhido não lista os hábitos. Fica como ideia para uma próxima sprint.
  - **Concluir tarefa pelo widget** chama o mesmo `EditRepository.setCompleted` do app: a tarefa entra no outbox, a sincronização é pedida e o XP é pago pelas regras da Sprint 8. Não há desfazer no widget (a tarefa some da lista); desfazer é no app, em "Concluídas hoje".
  - **Dados ao vivo:** numa sessão aberta, o Glance recompõe mas não roda `provideGlance` de novo, então o widget coleta um `Flow` (`todayFlow`) dentro do conteúdo. O teste no emulador pegou isso: a primeira versão lia os dados uma vez só, e a tarefa concluída continuava no widget.
  - **Atualização sem o app aberto:** `WidgetRefresher` observa as tabelas do widget pelo `InvalidationTracker` do Room (com 0,8 s de espera) e chama `updateAll`. Cobre qualquer escrita (app, sincronização, o próprio widget). A passagem do tempo fora de uma sessão fica com o `updatePeriodMillis` de 30 minutos, o mínimo do Android.
  - **Toques abrem o modo certo:** cabeçalho e eventos abrem Agenda (Hoje); o selo abre Hábitos. A `MainActivity` recebe o modo num extra e o `NavHost` usa o mesmo `switchMode` do arraste do título, que funciona também com o app já aberto. Gravar só o modo salvo não bastava: o `NavHost` lê o modo uma vez, na abertura.
  - **Sem prévia na lista de widgets:** o seletor mostra o nome, o tamanho e a descrição, com a prévia em branco. A prévia gerada (Android 15+) fica para depois.
- **14/12/2026 · Sprint 9b: abas Agenda e Hábitos no mesmo widget** (o dono do projeto testou e pediu: "mostrar as duas abas da agenda e dos hábitos dentro do mesmo card"; o botão do canto superior direito troca o widget para os hábitos). Escolhas do Claude:
  - **O botão troca o próprio widget, sem abrir o app:** na aba Agenda ele mostra "Hábitos N/M"; na aba Hábitos, "Agenda". A aba fica guardada no estado do Glance de cada widget (`PreferencesGlanceStateDefinition`), então dois widgets podem mostrar abas diferentes, e a aba continua depois de reiniciar o celular.
  - **Resumo da tela Hábitos:** "N de M hoje", barra do dia, "Média do mês" (a mesma `HabitProgress.monthAverage` da tela) e os hábitos de hoje com caixa para marcar e desmarcar. As metas e a grade do mês ficaram de fora, porque não cabem num 4 × 2; o título abre a tela Hábitos.
  - **Marcar pelo widget** grava em `habit_checks` como a tela Hábitos (`dao.check`/`uncheck`), e o XP sai das marcações como antes. O widget só mexe no dia de hoje, então a trava de hoje e ontem (`HabitLock`) é respeitada.
  - Isso substitui a escolha da Sprint 9 de mostrar os hábitos só como contagem, que abria o app.
- **14/12/2026 · Sprint 10: redesenho da Agenda, do editor de evento, do calendário de Hábitos e das telas de criar hábito e meta** (documento de melhorias do dono do projeto e as escolhas dele sobre os desenhos de exemplo: Agenda A, evento B, Hábitos A com os cartões de resumo, criar hábito A, criar meta A). Escolhas do Claude:
  - **"Dia importante" só no celular**, numa tabela nova `important_events` (banco v8, migração 7 → 8 que só cria a tabela). Como o alarme, nunca vai para o Google e pode ser marcado mesmo em evento só de leitura (recorrente ou de convidado). Some junto com a conta ao desconectar.
  - **Níveis:** 1 a 3 eventos importantes no dia, contando eventos que cobrem o dia (um de dia inteiro com vários dias marca cada um). O anel dourado dos dias perfeitos (`goldRing`) fica mais grosso a cada nível (1,5, 2,5 e 3,5 dp), com um halo a partir do 2, e as estrelinhas ★ no canto contam os importantes. Regras puras em `AgendaMonth`, com testes.
  - **Aviso dourado** no topo da Agenda quando o dia selecionado tem importantes ("Hoje é um dia importante" ou "<data> é um dia importante", com os títulos). Fica no mesmo item do cabeçalho do mês: num item próprio, a lista mantinha a rolagem no calendário e o aviso ficava escondido acima (o emulador mostrou isso).
  - **A Agenda virou um calendário do mês** (setas, arrastar para o lado e tocar no título para escolher um dia), no lugar da faixa da semana. Os pontinhos coloridos por conta continuam. **Os dias perfeitos dos hábitos saíram da Agenda**: o anel dourado agora quer dizer "dia importante" ali, e os dias perfeitos seguem em Hábitos (grade e cartão).
  - **Editor de evento em linhas com ícone** (como o Google Agenda): ✕ e Salvar no topo, título grande sem caixa, Dia inteiro, data e hora em linhas tocáveis, Dia importante em dourado, Alarme, "Lembretes do Google" recolhido numa linha que abre os detalhes, local e descrição sem caixa, conta e Excluir. Ícones novos em vetor (Material Icons, Apache 2.0).
  - **Hábitos:** dias da semana no topo e uma linha por semana; o elo dourado da série agora liga um dia ao da direita. A "Média do mês" saiu do cabeçalho e foi para os três cartões (média do mês, dias perfeitos do mês, hoje N/M).
  - **Criar hábito em folha inferior:** nome, sugestões (Ler, Treinar, Beber água, Meditar, Dormir cedo, Escrever; os emojis são só do botão, o nome fica sem eles), prévia de como o quadradinho do dia se divide com o hábito novo e "Anexar a uma meta (opcional)", que abre a janela de anexar logo depois de criar. Renomear continua na janela de antes.
  - **Criar meta em cartões:** nome, hábitos com − N + redondos, período e uma frase de resumo ("Bater Treinar 12× e Meditar 12× todo mês."). O botão diz "Criar meta" numa meta nova.

## 14/12/2026 · Widget sem lista rolável
**Decisão:** o widget "Hoje" usa `Column` em vez de `LazyColumn` nas duas abas e `SizeMode.Exact` para saber a própria altura; mostra só as linhas que cabem (`TodayWidgetPlanner.visibleRows`) e o resto vira "+ N itens no app", que abre o app.
**Motivo:** o dono do projeto relatou que a tela inicial travava ao chegar na página do widget. No Glance, cada item de `LazyColumn` vira um widget embutido num `ListView`, e o launcher remonta todos ao mostrar a página. O widget perde a rolagem, mas a lista completa está a um toque, no app.

## 15/12/2026 · Sprint 11: calendário de Hábitos por intensidade (opção A)
**Decisão:** o dia do calendário tem 5 tons (`HabitProgress.LEVELS`): 0 = nenhum hábito feito; o último = todos; os do meio arredondam a fração para cima (`ceil(fração × 3)`), então com 4 hábitos cada um feito escurece um tom e com 3 hábitos 1 feito já sai do cinza. Os tons são misturas do cinza do dia vazio com o verde de Hábitos (38% e 68%), o próprio verde e, no último, o verde 30% mais escuro (no tema escuro, 30% mais claro, como no GitHub). Dias futuros seguem com o cinza apagado.
**Motivo:** escolha do dono do projeto pela opção A dos mockups estilo GitHub. Arredondar para baixo pulava o tom mais claro com 3 hábitos. Os tons vêm do verde do tema, então funcionam nas aparências do Sprint 8.

## 15/12/2026 · Sprint 12: roleta diária e bônus de XP
**Decisão:** a escolha do dia fica em `daily_spin` (banco v9) e o prêmio é sorteado e gravado ao tocar em "Girar", antes da animação; se o app fechar no meio, a revelação volta com o mesmo prêmio. O multiplicador do dia é o prêmio (1x quando recusa ou quando o app não foi aberto) mais o bônus do semestre daquele dia, e vale sobre todo o XP do dia (hábitos, dia perfeito, série, metas e tarefas concluídas no dia). Ele entra no XP como a fonte `ROULETTE`: a diferença arredondada (meio para cima, `roundToInt`), gravada quando o dia trava. O bônus do semestre não fica abaixo de 0 em nenhum passo (um giro com 0 continua 0). O gatilho do giro é o botão "Girar" ou um toque na roleta (escolha do Claude no mockup v3). Fora das telas principais (Perfil, Temas, editor), a roleta espera a volta para uma delas. Com a roleta aberta, o voltar do Android não fecha nada (só fecha a folha de recusa).
**Motivo:** pedidos do dono do projeto de 15/12 (mockup v4 aprovado). Gravar antes de girar impede sortear de novo fechando o app. Tarefas sincronizadas depois que o dia travou não recebem o multiplicador (ficam em 1x): o dia já foi gravado.

## 15/12/2026 · Sprint 13: app em pt-BR e inglês
**Decisão:** o `values/strings.xml` continua em pt-BR (regra 7 da seção 11 da especificação) e o inglês entra em `values-en/`. Datas saem de esqueletos do Android (`DateFormat.getBestDateTimePattern`) com o idioma atual, e não mais de padrões fixos com `Locale("pt-BR")`. O app declara pt-BR e inglês no `localeConfig`, para o idioma por app do Android 13+. Horários continuam em 24 h nas duas línguas.
**Motivo:** pedido do dono do projeto de uma versão em inglês. Manter o pt-BR como padrão não mexe no que o dono do projeto usa; um celular em outro idioma (nem pt nem en) vê pt-BR, o que pode mudar quando o app for publicado.

## 16/12/2026 · Sprint 14: brilho no canto ao subir de nível
**Decisão:** ao subir de nível, um degradê radial sai do canto superior direito da tela, nas cores do anel do tema da comemoração, e dura os mesmos 2,6 s do cartão "Nível N!", que continua junto. Não recebe toques e não tem texto.
**Motivo:** pedido do dono do projeto de uma animação vinda do canto da tela ao subir de nível. As cores seguem a regra dos temas (o tema muda o estilo da comemoração, não as cores do app).
