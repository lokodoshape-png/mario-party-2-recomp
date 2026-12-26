// The menus' text in Brazilian Portuguese. RecompFrontend's elements hand each text to one translator as they set it
// (recompui::set_text_translator, android/patches/RecompFrontend.patch), and this is it: a text in `whole` is replaced,
// one that begins with a key of `beginnings` is replaced whole too (a long description, by enough of it to know it), and
// one that begins with a key of `labels` keeps what follows the key (a name, a number).

#include <string>
#include <string_view>
#include <unordered_map>
#include <utility>

#include "elements/ui_element.h"

#include "menu_text.h"

// The options' values are shown in capitals by RmlUi, which knows only ASCII's: the ones with accents are in capitals here.
static const std::unordered_map<std::string_view, std::string_view> whole = {
    { "Start Game", "Jogar" }, { "Start game", "Jogar" }, { "Load ROM", "Carregar ROM" }, { "Controls", "Controles" },
    { "Settings", "Configurações" }, { "Exit", "Sair" }, { "Quit", "Sair" }, { "General", "Geral" },
    { "Graphics", "Gráficos" }, { "Sound", "Som" }, { "Online", "Online" }, { "Back", "Voltar" }, { "Go back", "Voltar" },
    { "Apply", "Aplicar" }, { "Discard", "Descartar" }, { "Cancel", "Cancelar" }, { "Close", "Fechar" },
    { "Confirm", "Confirmar" }, { "Retry", "Tentar de novo" }, { "Select", "Selecionar" }, { "Yes", "Sim" },
    { "No", "Não" }, { "On", "Ligado" }, { "Off", "Desligado" }, { "None", "Nenhum" }, { "Auto", "AUTOMÁTICO" },
    { "Manual", "Manual" }, { "Display", "Tela" }, { "Expand", "Expandir" }, { "Fast", "RÁPIDO" },
    { "Smooth", "Suave" }, { "Sharp", "NÍTIDO" }, { "Nearest", "Pixelado" }, { "Reduced", "Reduzido" },
    { "Windowed", "Janela" }, { "Fullscreen", "Tela cheia" }, { "Clamp16x9", "ATÉ 16:9" }, { "Clamp 16:9", "ATÉ 16:9" },
    { "Original 2x", "Original 2x" }, { "Original (4:3)", "Original (4:3)" }, { "Zoom to Fill", "Preencher a tela" },
    { "High Detail", "Mais detalhes" }, { "Hide During Animation", "OCULTAR NA ANIMAÇÃO" },
    { "Available", "Disponível" }, { "Configure", "Configurar" }, { "Overwrite", "Substituir" },
    { "Reassign", "Atribuir de novo" }, { "Profile", "Perfil" }, { "Edit Profile", "Editar o perfil" },
    { "Assign Players", "Definir jogadores" }, { "Assign players", "Definir jogadores" },
    { "Keep players", "Manter jogadores" }, { "Reset to defaults", "Restaurar o padrão" },
    { "Please Wait", "Aguarde" }, { "Installing Mods", "Instalando mods" }, { "Error Installing Mods", "Erro ao instalar mods" },
    { "Install Mods", "Instalar mods" }, { "Open Mods Folder", "Abrir a pasta de mods" },
    { "Overwrite Mods?", "Substituir os mods?" }, { "Authors:", "Autores:" }, { "Select Game Mode", "Escolha o modo de jogo" },
    { "Are you sure you want to quit?", "Quer mesmo sair?" }, { "Failed to open ROM file.", "Não foi possível abrir a ROM." },
    { "Any progress since your last save will be lost.", "Tudo o que você fez desde o último salvamento será perdido." },
    { "Would you like to apply or discard the changes?", "Quer aplicar ou descartar as mudanças?" },
    { "Graphics options have changed", "As opções de gráficos mudaram" },
    { "This is not a valid ROM file.", "Este arquivo não é uma ROM válida." },
    { "This ROM is not the correct game.", "Esta ROM não é do jogo certo." },
    { "This game isn't supported yet.", "Este jogo ainda não funciona aqui." },
    { "An unknown error has occurred.", "Ocorreu um erro desconhecido." },
    { "You have no mods. Go get some!", "Você ainda não tem mods." },
    { "A currently enabled mod requires this mod", "Um mod ativado precisa deste mod" },
    // The General tab.
    { "Rumble Strength", "Força da vibração" }, { "Gyro Sensitivity", "Sensibilidade do giroscópio" },
    { "Mouse Sensitivity", "Sensibilidade do mouse" }, { "Joystick Deadzone", "Zona morta do analógico" },
    { "Background Input Mode", "Controle em segundo plano" }, { "Debug Mode", "Modo de depuração" },
    { "Enables debugging features.", "Ativa recursos de depuração." }, { "Board Movement", "Andar no tabuleiro" },
    { "Map Scrolling", "Rolagem do mapa" }, { "Character Models", "Modelos dos personagens" },
    { "Message Box Text", "Texto das caixas de mensagem" },
    { "Applies a deadzone to joystick inputs.", "Ignora os movimentos pequenos do analógico." },
    // The Graphics tab.
    { "Resolution", "Resolução" }, { "Downsampling Quality", "Qualidade da redução" }, { "Aspect Ratio", "Proporção da tela" },
    { "Window Mode", "Modo de janela" }, { "Framerate", "Quadros por segundo" }, { "MS Anti-Aliasing", "Suavização (MSAA)" },
    { "Texture LOD", "Texturas distantes" }, { "Texture Filtering", "Filtro de texturas" }, { "HUD Placement", "Posição do placar" },
    { "Graphics API", "API gráfica" }, { "High Precision Framebuffer", "Imagem de alta precisão" },
    { "See-Through Models", "Modelos transparentes" }, { "2D Backgrounds", "Fundos 2D" }, { "Input Lag", "Atraso do controle" },
    { "Console Grain", "Granulação do console" }, { "Dev Mode", "Modo de desenvolvedor" },
    { "Enables developer features.", "Ativa recursos de desenvolvedor." },
    { "Selects the graphics API to use.", "Escolhe a API gráfica usada." },
    { "Sets whether to use a high precision framebuffer.", "Define se a imagem é desenhada em alta precisão de cor." },
    { "Downsampling is not available at auto resolution", "Indisponível na resolução automática" },
    { "Rendered in 480p and scaled to 240p", "Desenhado em 480p e reduzido para 240p" },
    { "Rendered in 960p and scaled to 240p", "Desenhado em 960p e reduzido para 240p" },
    { "Rendered in 960p and scaled to 480p", "Desenhado em 960p e reduzido para 480p" },
    { "Rendered in 4K and scaled to 480p", "Desenhado em 4K e reduzido para 480p" },
    { "Not available (missing sample positions support)", "Indisponível neste aparelho" },
    // The Sound tab.
    { "Main Volume", "Volume geral" }, { "Controls the main volume of the game.", "Ajusta o volume geral do jogo." },
    // The Controls tab.
    { "Controller", "Controle" }, { "Keyboard", "Teclado" }, { "Controller (SP)", "Controle (1 jogador)" },
    { "Keyboard (SP)", "Teclado (1 jogador)" }, { "Menu Inputs", "Comandos dos menus" }, { "Up", "Cima" }, { "Down", "Baixo" },
    { "Left", "Esquerda" }, { "Right", "Direita" }, { "C Up", "C cima" }, { "C Down", "C baixo" },
    { "C Left", "C esquerda" }, { "C Right", "C direita" }, { "D-Pad Up", "Direcional cima" },
    { "D-Pad Down", "Direcional baixo" }, { "D-Pad Left", "Direcional esquerda" },
    { "D-Pad Right", "Direcional direita" }, { "Toggle Menu", "Abrir o menu" }, { "Accept (Menu)", "Aceitar (menu)" },
    { "Apply (Menu)", "Aplicar (menu)" }, { "Back (Menu)", "Voltar (menu)" }, { "Tab Left (Menu)", "Aba à esquerda (menu)" },
    { "Tab Right (Menu)", "Aba à direita (menu)" },
    { "Open or close this configuration menu from in game.", "Abre ou fecha este menu durante o jogo." },
    // The Online tab.
    { "Your name", "Seu nome" }, { "Host a room", "Criar uma sala" }, { "Host with a room code", "Criar com código de sala" },
    { "Join a room", "Entrar em uma sala" }, { "Host's address", "Endereço de quem criou" }, { "Room code", "Código da sala" },
    { "Your room", "Sua sala" }, { "The room", "A sala" }, { "Controller ports", "Portas de controle" },
    { "Nobody (the computer, or no one)", "Ninguém (o computador ou vazio)" }, { "Input delay", "Atraso dos comandos" },
    { "Auto, the least that doesn't stall", "Automático, o menor sem travar" }, { "Not ready", "Não está pronto" },
    { "Ready", "Pronto" }, { "Host", "Criar" }, { "Join", "Entrar" }, { "Leave", "Sair" }, { "Port", "Porta" },
    { "Your save (every player plays on a copy of it)", "Seu jogo salvo (todos jogam em uma cópia dele)" },
    { "Close the room", "Fechar a sala" }, { "Opening a room…", "Abrindo a sala…" },
    { "Waiting for the host to answer…", "Aguardando a resposta de quem criou…" },
    { "Waiting for the other players…", "Aguardando os outros jogadores…" },
    { "Your game differs from the host's:", "Seu jogo é diferente do de quem criou:" },
    { "The port is a number from 1 to 65535.", "A porta é um número de 1 a 65535." },
};

static const std::pair<std::string_view, std::string_view> beginnings[] = {
    { "This ROM is the correct game, but the wrong version.", "Esta ROM é do jogo certo, mas de outra versão. Use a versão americana (NTSC-U) de N64." },
    { "Controls the strength of rumble", "Ajusta a força da vibração do controle. <b>Em zero, a vibração fica desligada.</b>" },
    { "Controls the sensitivity of gyro", "Ajusta a sensibilidade do giroscópio nos controles que têm um. <b>Em zero, ele fica desligado.</b>" },
    { "Controls the sensitivity of mouse", "Ajusta a sensibilidade da mira pelo mouse. <b>Em zero, ela fica desligada.</b>" },
    { "Allows the game to read controller input when out of focus.", "O jogo continua lendo o controle quando não está em primeiro plano." },
    { "How fast the players walk from space to space", "A velocidade dos jogadores ao andar no tabuleiro.<br/><b>Rápido:</b> na metade do tempo. <b>Original:</b> como no console." },
    { "How fast the view moves when you look around", "A velocidade da câmera ao olhar o mapa do tabuleiro.<br/><b>Rápido:</b> duas vezes mais rápida. <b>Original:</b> como no console." },
    { "Which of a character's models the game draws.", "Qual modelo de cada personagem o jogo desenha.<br/><b>Mais detalhes:</b> sempre o mais detalhado, a partir do próximo minijogo ou tela. <b>Original:</b> o que cada cena escolhe, como no console." },
    { "The text of a message box while the box opens", "O texto das caixas de mensagem enquanto elas abrem e fecham.<br/><b>Original:</b> aparece espremido com a caixa, como no console. <b>Ocultar na animação:</b> aparece só com a caixa aberta." },
    { "The fine grain the console draws", "A granulação fina que o console desenha sobre partes da imagem.<br/><b>Ligado:</b> como no console. <b>Desligado:</b> imagem lisa." },
    { "How soon what you press shows on screen.", "Quanto demora para o que você aperta aparecer na tela.<br/><b>Reduzido:</b> cada quadro aparece assim que fica pronto. <b>Original:</b> como no console." },
    { "How a model the game draws see-through", "Como o jogo desenha os modelos transparentes.<br/><b>Suave:</b> sem linhas nas emendas. <b>Original:</b> como no console, com linhas claras e escuras nas emendas." },
    { "How a 2D picture of the screen's size", "Como as imagens 2D de tela inteira aparecem em telas largas.<br/><b>Original (4:3):</b> a imagem inteira, com barras pretas dos lados. <b>Preencher a tela:</b> aproxima até preencher a largura, cortando um pouco em cima e embaixo." },
    { "Sets the output resolution of the game.", "A resolução da imagem. <b>Original:</b> 240p, como no console. <b>Original 2x:</b> 480p. <b>Automático:</b> a da tela do aparelho. <b>720p a 4K:</b> sempre essa, mesmo em outra tela; as mais altas pesam e gastam mais bateria." },
    { "Renders at a higher resolution and scales it down", "Desenha em resolução maior e reduz a imagem, para mais qualidade. Só funciona nas resoluções <b>Original</b> e <b>Original 2x</b>, e pode pesar em aparelhos simples." },
    { "Sets the horizontal aspect ratio.", "A largura da imagem. <b>Original:</b> 4:3, como no console. <b>Expandir:</b> usa a tela inteira do aparelho." },
    { "Sets the game's output framerate.", "Quantos quadros por segundo aparecem. Não muda a velocidade do jogo.<br/><b>Original:</b> como no console. <b>Tela:</b> a taxa de atualização do aparelho. <b>Manual:</b> o limite que você escolher." },
    { "Sets the multisample anti-aliasing", "Suaviza o serrilhado das bordas, com algum custo de desempenho. Só aparece se o chip gráfico do aparelho permitir." },
    { "Sets how far away textures switch", "A que distância as texturas trocam por versões menores. <b>Nítido:</b> o que está longe continua nítido. <b>Original:</b> como no console, com o fundo mais suave." },
    { "Sets how textures are smoothed when drawn.", "Como as texturas são suavizadas. <b>Original:</b> como o jogo faz. <b>Pixelado:</b> todas com os pixels nítidos." },
    { "Adjusts the placement of HUD elements", "Onde ficam os painéis dos jogadores. <b>Expandir:</b> nas bordas da tela do aparelho." },
    { "Sets whether the game should display", "Define se o jogo aparece em janela ou em tela cheia." },
    { "In the recomp interface, if changes", "Nos menus, aplica as mudanças feitas nas configurações." },
    { "In the recomp interface, performs the action", "Nos menus, ativa o item destacado." },
    { "In the recomp interface, returns to the header", "Nos menus, volta ao anterior." },
    { "In the recomp interface, switches the active tab to the one on the left", "Nos menus, vai para a aba à esquerda." },
    { "In the recomp interface, switches the active tab to the one on the right", "Nos menus, vai para a aba à direita." },
    { "Play with friends on other computers.", "Jogue com amigos em outros aparelhos. Todos precisam do mesmo jogo, com os mesmos mods e configurações: a sala confere isso antes de começar." },
    { "The provided mod(s) must be installed without extracting", "Instale os mods sem extrair o ZIP: escolha o próprio arquivo ZIP." },
};

static const std::pair<std::string_view, std::string_view> labels[] = {
    { "Player ", "Jogador " }, { "Close: ", "Fechar: " }, { "Keyboard ", "Teclado " }, { "Controller ", "Controle " }, { "Editing: ", "Editando: " },
    { "Room code: ", "Código da sala: " }, { "Joining room ", "Entrando na sala " }, { "Joining ", "Entrando em " },
    { "Port ", "Porta " }, { "At least ", "Pelo menos " }, { "Failed to install ", "Não foi possível instalar " },
    { "Unable to install ", "Não foi possível instalar " }, { "No mods found in ", "Nenhum mod em " },
};

static bool starts(std::string_view text, std::string_view key) {
    return text.substr(0, key.size()) == key;
}

static bool translate(std::string_view text, std::string& out) {
    if (auto found = whole.find(text); found != whole.end()) {
        out = found->second;
        return true;
    }
    for (const auto& [key, value] : beginnings) {
        if (starts(text, key)) {
            out = value;
            return true;
        }
    }
    for (const auto& [key, value] : labels) {
        if (starts(text, key)) {
            out = std::string(value) + std::string(text.substr(key.size()));
            return true;
        }
    }
    return false;
}

void mp_menu_text::set_portuguese(bool portuguese) {
    recompui::set_text_translator(portuguese ? translate : nullptr);
}
