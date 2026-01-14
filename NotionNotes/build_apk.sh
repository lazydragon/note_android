#!/bin/bash

# Notion Notes APK Build Script
# This script builds a release APK for distribution

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${GREEN}=== Notion Notes APK Builder ===${NC}"
echo ""

# Check for local.properties
LOCAL_PROPS="local.properties"
if [ ! -f "$LOCAL_PROPS" ]; then
    echo -e "${YELLOW}Warning: local.properties not found.${NC}"
    echo "Creating template local.properties..."
    cat > "$LOCAL_PROPS" << 'EOF'
# Notion API credentials (required for OAuth)
notion.client.id=your_notion_client_id
notion.client.secret=your_notion_client_secret

# Keystore configuration for release signing (optional for debug builds)
# keystore.path=keystore/release.keystore
# keystore.password=your_keystore_password
# keystore.key.alias=your_key_alias
# keystore.key.password=your_key_password
EOF
    echo -e "${YELLOW}Please edit local.properties with your Notion API credentials.${NC}"
fi

# Check for keystore
KEYSTORE_PATH=$(grep "keystore.path" "$LOCAL_PROPS" 2>/dev/null | cut -d'=' -f2 | tr -d ' ')

if [ -z "$KEYSTORE_PATH" ] || [ ! -f "$KEYSTORE_PATH" ]; then
    echo -e "${YELLOW}No keystore configured. Would you like to generate one? (y/n)${NC}"
    read -r GENERATE_KEYSTORE
    
    if [ "$GENERATE_KEYSTORE" = "y" ] || [ "$GENERATE_KEYSTORE" = "Y" ]; then
        mkdir -p keystore
        KEYSTORE_PATH="keystore/release.keystore"
        
        echo ""
        echo "Generating release keystore..."
        echo -e "${YELLOW}Please provide the following information:${NC}"
        
        read -p "Key alias (default: notionnotes): " KEY_ALIAS
        KEY_ALIAS=${KEY_ALIAS:-notionnotes}
        
        read -sp "Keystore password (min 6 chars): " STORE_PASS
        echo ""
        read -sp "Key password (min 6 chars): " KEY_PASS
        echo ""
        
        read -p "Your name (CN): " CN_NAME
        read -p "Organization (O): " ORG_NAME
        read -p "Country code (C, e.g., US): " COUNTRY
        
        keytool -genkeypair \
            -v \
            -keystore "$KEYSTORE_PATH" \
            -keyalg RSA \
            -keysize 2048 \
            -validity 10000 \
            -alias "$KEY_ALIAS" \
            -storepass "$STORE_PASS" \
            -keypass "$KEY_PASS" \
            -dname "CN=$CN_NAME, O=$ORG_NAME, C=$COUNTRY"
        
        echo ""
        echo -e "${GREEN}Keystore generated at: $KEYSTORE_PATH${NC}"
        
        # Update local.properties with keystore info
        echo "" >> "$LOCAL_PROPS"
        echo "# Release keystore configuration" >> "$LOCAL_PROPS"
        echo "keystore.path=$KEYSTORE_PATH" >> "$LOCAL_PROPS"
        echo "keystore.password=$STORE_PASS" >> "$LOCAL_PROPS"
        echo "keystore.key.alias=$KEY_ALIAS" >> "$LOCAL_PROPS"
        echo "keystore.key.password=$KEY_PASS" >> "$LOCAL_PROPS"
        
        echo -e "${GREEN}local.properties updated with keystore configuration.${NC}"
    else
        echo -e "${YELLOW}Building unsigned APK (debug signing will be used)...${NC}"
    fi
fi

echo ""
echo "Cleaning previous builds..."
./gradlew clean

echo ""
echo "Building release APK..."
./gradlew assembleRelease

# Find the output APK
APK_PATH="app/build/outputs/apk/release/app-release.apk"
UNSIGNED_APK_PATH="app/build/outputs/apk/release/app-release-unsigned.apk"

if [ -f "$APK_PATH" ]; then
    OUTPUT_DIR="output"
    mkdir -p "$OUTPUT_DIR"
    
    TIMESTAMP=$(date +%Y%m%d_%H%M%S)
    FINAL_APK="$OUTPUT_DIR/NotionNotes_v1.0_$TIMESTAMP.apk"
    
    cp "$APK_PATH" "$FINAL_APK"
    
    echo ""
    echo -e "${GREEN}=== Build Successful ===${NC}"
    echo ""
    echo "APK location: $FINAL_APK"
    echo "APK size: $(du -h "$FINAL_APK" | cut -f1)"
    echo ""
    echo -e "${GREEN}Installation instructions:${NC}"
    echo "1. Transfer the APK to your Android device"
    echo "2. Enable 'Install from unknown sources' in Settings"
    echo "3. Open the APK file to install"
    echo ""
    echo -e "${YELLOW}Note: Before using the app, ensure you have:${NC}"
    echo "1. Created a Notion integration at https://www.notion.so/my-integrations"
    echo "2. Added your client ID and secret to local.properties"
    echo "3. Set the redirect URI to: notionnotes://oauth/callback"
elif [ -f "$UNSIGNED_APK_PATH" ]; then
    echo ""
    echo -e "${YELLOW}=== Build Complete (Unsigned) ===${NC}"
    echo ""
    echo "Unsigned APK location: $UNSIGNED_APK_PATH"
    echo ""
    echo -e "${YELLOW}To sign this APK, configure keystore in local.properties and rebuild.${NC}"
else
    echo ""
    echo -e "${RED}=== Build Failed ===${NC}"
    echo "Check the build output above for errors."
    exit 1
fi
