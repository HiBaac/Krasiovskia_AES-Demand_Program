Thanks for downloading its free application 
Make sure you have java 25 as it compiled in it
how to launch it? Simple unzip folder then open it. select run with java 25
If yall need it in start up search bar type 
mkdir -p ~/.local/share/applications

printf '[Desktop Entry]\nName=Krasiovskia AES Demand\nComment=Krasiovskia AES Demand Program\nExec=/usr/lib/jvm/java-25-openjdk/bin/java -jar "%s/Krasiovskia_AES-Demand_Program.jar"\nPath=%s\nIcon=%s/icon.png\nTerminal=false\nType=Application\nCategories=Game;\n' ~/Загрузки/Krasiovskia_AES-Demand_Program ~/Загрузки/Krasiovskia_AES-Demand_Program ~/Загрузки/Krasiovskia_AES-Demand_Program > ~/.local/share/applications/krasiovskia-aes-demand.desktop

Russian language  is Up

English language is Down

mkdir -p ~/.local/share/applications
printf '[Desktop Entry]\nName=Krasiovskia AES Demand\nComment=Krasiovskia AES Demand Program\nExec=/usr/lib/jvm/java-25-openjdk/bin/java -jar "%s/Downloads/Krasiovskia_AES-Demand_Program/Krasiovskia_AES-Demand_Program.jar"\nPath=%s/Downloads/Krasiovskia_AES-Demand_Program\nIcon=%s/Downloads/Krasiovskia_AES-Demand_Program/icon.png\nTerminal=false\nType=Application\nCategories=Game;\n' "$HOME" "$HOME" "$HOME" > ~/.local/share/applications/krasiovskia-aes-demand.desktop
update-desktop-database ~/.local/share/applications
ENGLISH VERSION IS  LINE 8

AVAIBLE ONLY FOR DEVELOPER PURPORSES 
