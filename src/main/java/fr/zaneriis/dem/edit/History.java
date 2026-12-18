package fr.zaneriis.dem.edit;

import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.Deque;

public final class History {
	private static final int MAX = 200;
	private final Deque<EditAction> undo = new ArrayDeque<>();
	private final Deque<EditAction> redo = new ArrayDeque<>();

	public void push(EditAction action) {
		undo.push(action);
		redo.clear();
		while (undo.size() > MAX) {
			undo.removeLast();
		}
	}

	public void undo() {
		EditAction action = undo.poll();
		if (action == null) {
			EditCommands.message(Component.translatable("dem.message.nothing_to_undo"));
			return;
		}
		action.undo();
		redo.push(action);
		EditCommands.message(Component.translatable("dem.message.undone", action.label()));
	}

	public void redo() {
		EditAction action = redo.poll();
		if (action == null) {
			EditCommands.message(Component.translatable("dem.message.nothing_to_redo"));
			return;
		}
		action.redo();
		undo.push(action);
		EditCommands.message(Component.translatable("dem.message.redone", action.label()));
	}

	public void clear() {
		undo.clear();
		redo.clear();
	}
}
