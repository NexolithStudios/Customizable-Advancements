
#!/usr/bin/env bash
set -euo pipefail

# Oh My Posh
mkdir -p "$HOME/.local/bin"
curl -fsSL https://ohmyposh.dev/install.sh | bash -s -- -d "$HOME/.local/bin"

mkdir -p "$HOME/.config/oh-my-posh"
cp .devcontainer/theme.omp.json \
  "$HOME/.config/oh-my-posh/theme.omp.json"

# Oh My Zsh plugins
ZSH_CUSTOM="${ZSH_CUSTOM:-$HOME/.oh-my-zsh/custom}"

if [ ! -d "$ZSH_CUSTOM/plugins/zsh-autosuggestions" ]; then
  git clone --depth=1 \
    https://github.com/zsh-users/zsh-autosuggestions \
    "$ZSH_CUSTOM/plugins/zsh-autosuggestions"
fi

if [ ! -d "$ZSH_CUSTOM/plugins/zsh-syntax-highlighting" ]; then
  git clone --depth=1 \
    https://github.com/zsh-users/zsh-syntax-highlighting \
    "$ZSH_CUSTOM/plugins/zsh-syntax-highlighting"
fi

# Configure Oh My Zsh
sed -i 's/^ZSH_THEME=.*/ZSH_THEME=""/' "$HOME/.zshrc"

sed -i \
  's/^plugins=(.*)/plugins=(git zsh-autosuggestions zsh-syntax-highlighting)/' \
  "$HOME/.zshrc"

# Initialize Oh My Posh
if ! grep -q 'oh-my-posh init' "$HOME/.zshrc"; then
  cat >> "$HOME/.zshrc" <<'EOF'

export PATH="$HOME/.local/bin:$PATH"

eval "$(oh-my-posh init zsh --config ~/.config/oh-my-posh/theme.omp.json)"
EOF
fi

echo "Java development environment configured!"